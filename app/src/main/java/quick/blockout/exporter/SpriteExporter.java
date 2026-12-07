package quick.blockout.exporter;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
import quick.blockout.mesh.Mesh;

/**
 * Renders the mesh from several angles into square PNGs with a transparent background,
 * one file per {@link ViewAngle}, using a small software rasterizer.
 *
 * <p>The projection is orthographic. The view is framed on the mesh's bounding sphere,
 * which looks the same from every direction, so the model has the same scale in every
 * sprite. The light is re-aimed for every shot: it comes from the side of the model
 * opposite the camera and shines toward the camera, tilted down {@value #LIGHT_PITCH}
 * degrees, whatever the camera's own pitch.
 */
public final class SpriteExporter implements Exporter {

    /** Each output pixel is the average of SUPERSAMPLE x SUPERSAMPLE samples (anti-aliasing). */
    private static final int SUPERSAMPLE = 2;

    private static final double AMBIENT = 0.3;
    private static final double DIFFUSE = 0.7;
    private static final double[] BASE_COLOR = {0.85, 0.80, 0.72};
    /** How far the light points down from horizontal, in degrees. */
    private static final double LIGHT_PITCH = 45;

    private final int size;
    private final List<ViewAngle> angles;

    /**
     * @param size   width and height of each sprite, in pixels
     * @param angles one sprite is written per angle
     */
    public SpriteExporter(int size, List<ViewAngle> angles) {
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive: " + size);
        }
        if (angles.isEmpty()) {
            throw new IllegalArgumentException("at least one angle is needed");
        }
        this.size = size;
        this.angles = List.copyOf(angles);
    }

    /** Writes one PNG per angle into the directory {@code out}, named by {@link ViewAngle#fileName()}. */
    @Override
    public void export(Mesh mesh, Path out) throws IOException {
        Files.createDirectories(out);
        BoundingSphere sphere = BoundingSphere.of(mesh.positions());
        for (ViewAngle angle : angles) {
            BufferedImage image = render(mesh, sphere, angle);
            Path file = out.resolve(angle.fileName() + ".png");
            if (!ImageIO.write(image, "png", file.toFile())) {
                throw new IOException("no PNG writer available");
            }
        }
    }

    private BufferedImage render(Mesh mesh, BoundingSphere sphere, ViewAngle angle) {
        Camera camera = Camera.orbit(angle);
        double[] toLight = towardLight(angle);
        int samples = size * SUPERSAMPLE;
        double scale = samples / 2.0 / sphere.radius();

        float[] positions = mesh.positions();
        float[] normals = mesh.normals();
        int vertexCount = mesh.vertexCount();

        // Project every vertex once: screen x/y in samples (y down), depth (larger is
        // nearer the camera), and its Lambert brightness.
        double[] sx = new double[vertexCount];
        double[] sy = new double[vertexCount];
        double[] depth = new double[vertexCount];
        double[] light = new double[vertexCount];
        for (int v = 0; v < vertexCount; v++) {
            int i = v * 3;
            double x = positions[i] - sphere.cx();
            double y = positions[i + 1] - sphere.cy();
            double z = positions[i + 2] - sphere.cz();
            sx[v] = samples / 2.0 + camera.right(x, y, z) * scale;
            sy[v] = samples / 2.0 - camera.up(x, y, z) * scale;
            depth[v] = camera.back(x, y, z);

            double lambert = Math.max(0,
                    normals[i] * toLight[0] + normals[i + 1] * toLight[1] + normals[i + 2] * toLight[2]);
            light[v] = AMBIENT + DIFFUSE * lambert;
        }

        double[] zBuffer = new double[samples * samples];
        Arrays.fill(zBuffer, Double.NEGATIVE_INFINITY);
        double[] brightness = new double[samples * samples];

        int[] indices = mesh.indices();
        for (int t = 0; t < indices.length; t += 3) {
            int a = indices[t];
            int b = indices[t + 1];
            int c = indices[t + 2];
            // Counter-clockwise triangles facing the camera come out clockwise once y
            // points down, so their signed area is negative; the rest face away.
            double area = edge(sx[a], sy[a], sx[b], sy[b], sx[c], sy[c]);
            if (area >= 0) {
                continue;
            }
            int minX = Math.max(0, (int) Math.floor(Math.min(sx[a], Math.min(sx[b], sx[c]))));
            int maxX = Math.min(samples - 1, (int) Math.ceil(Math.max(sx[a], Math.max(sx[b], sx[c]))));
            int minY = Math.max(0, (int) Math.floor(Math.min(sy[a], Math.min(sy[b], sy[c]))));
            int maxY = Math.min(samples - 1, (int) Math.ceil(Math.max(sy[a], Math.max(sy[b], sy[c]))));
            for (int py = minY; py <= maxY; py++) {
                double y = py + 0.5;
                for (int px = minX; px <= maxX; px++) {
                    double x = px + 0.5;
                    // Barycentric weights; all non-negative means the sample is inside.
                    double wa = edge(sx[b], sy[b], sx[c], sy[c], x, y) / area;
                    double wb = edge(sx[c], sy[c], sx[a], sy[a], x, y) / area;
                    double wc = 1 - wa - wb;
                    if (wa < 0 || wb < 0 || wc < 0) {
                        continue;
                    }
                    double z = wa * depth[a] + wb * depth[b] + wc * depth[c];
                    int index = py * samples + px;
                    if (z > zBuffer[index]) {
                        zBuffer[index] = z;
                        brightness[index] = wa * light[a] + wb * light[b] + wc * light[c];
                    }
                }
            }
        }
        return downsample(zBuffer, brightness, samples);
    }

    /** Averages each SUPERSAMPLE x SUPERSAMPLE block; uncovered samples are transparent. */
    private BufferedImage downsample(double[] zBuffer, double[] brightness, int samples) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int covered = 0;
                double sum = 0;
                for (int dy = 0; dy < SUPERSAMPLE; dy++) {
                    for (int dx = 0; dx < SUPERSAMPLE; dx++) {
                        int index = (y * SUPERSAMPLE + dy) * samples + (x * SUPERSAMPLE + dx);
                        if (zBuffer[index] != Double.NEGATIVE_INFINITY) {
                            covered++;
                            sum += brightness[index];
                        }
                    }
                }
                if (covered == 0) {
                    continue;
                }
                double shade = sum / covered;
                int alpha = (int) Math.round(255.0 * covered / (SUPERSAMPLE * SUPERSAMPLE));
                int r = channel(BASE_COLOR[0] * shade);
                int g = channel(BASE_COLOR[1] * shade);
                int b = channel(BASE_COLOR[2] * shade);
                image.setRGB(x, y, alpha << 24 | r << 16 | g << 8 | b);
            }
        }
        return image;
    }

    /** Twice the signed area of triangle (a, b, p). */
    private static double edge(double ax, double ay, double bx, double by, double px, double py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }

    private static int channel(double value) {
        return (int) Math.round(Math.min(1, Math.max(0, value)) * 255);
    }

    /**
     * Unit vector in world space from the model toward the light: horizontally on the
     * far side from the camera, and raised {@link #LIGHT_PITCH} degrees, so the light
     * travels toward the camera while pointing down.
     */
    private static double[] towardLight(ViewAngle angle) {
        double yaw = Math.toRadians(angle.yaw());
        double pitch = Math.toRadians(LIGHT_PITCH);
        return new double[] {
            -Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch)
        };
    }

    /** Orthonormal camera axes in world space; {@code back} points from the model toward the camera. */
    private record Camera(double[] right, double[] up, double[] back) {

        static Camera orbit(ViewAngle angle) {
            double yaw = Math.toRadians(angle.yaw());
            double pitch = Math.toRadians(angle.pitch());
            double[] back = {
                Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)
            };
            // Taken from yaw alone, so it stays valid even when looking straight down.
            double[] right = {Math.cos(yaw), 0, -Math.sin(yaw)};
            double[] up = {
                back[1] * right[2] - back[2] * right[1],
                back[2] * right[0] - back[0] * right[2],
                back[0] * right[1] - back[1] * right[0]
            };
            return new Camera(right, up, back);
        }

        double right(double x, double y, double z) {
            return x * right[0] + y * right[1] + z * right[2];
        }

        double up(double x, double y, double z) {
            return x * up[0] + y * up[1] + z * up[2];
        }

        double back(double x, double y, double z) {
            return x * back[0] + y * back[1] + z * back[2];
        }
    }

    /** Centered on the bounding box center; contains every vertex. */
    private record BoundingSphere(double cx, double cy, double cz, double radius) {

        static BoundingSphere of(float[] positions) {
            if (positions.length == 0) {
                return new BoundingSphere(0, 0, 0, 1);
            }
            double[] min = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
            double[] max = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
            for (int i = 0; i < positions.length; i++) {
                min[i % 3] = Math.min(min[i % 3], positions[i]);
                max[i % 3] = Math.max(max[i % 3], positions[i]);
            }
            double cx = (min[0] + max[0]) / 2;
            double cy = (min[1] + max[1]) / 2;
            double cz = (min[2] + max[2]) / 2;
            double radiusSquared = 0;
            for (int i = 0; i < positions.length; i += 3) {
                double dx = positions[i] - cx;
                double dy = positions[i + 1] - cy;
                double dz = positions[i + 2] - cz;
                radiusSquared = Math.max(radiusSquared, dx * dx + dy * dy + dz * dz);
            }
            double radius = Math.sqrt(radiusSquared);
            return new BoundingSphere(cx, cy, cz, radius > 0 ? radius : 1);
        }
    }
}
