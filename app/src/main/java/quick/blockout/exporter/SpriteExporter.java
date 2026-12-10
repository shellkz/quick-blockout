package quick.blockout.exporter;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
 * degrees, whatever the camera's own pitch. An {@link AmbientCube}, also set relative to
 * the camera, fills in the sides the main light misses ({@link #withAmbient}).
 *
 * <p>Two optional tints help tell apart parallel faces, which Lambert lighting alone
 * shades the same. Both start off.
 * <ul>
 *   <li>{@link #withAxisGradient}: tints by world position along an axis, so the tint
 *       stays on the same part of the model from every angle.
 *   <li>{@link #withDepthShading}: tints by distance along the view, so farther
 *       surfaces fade.
 * </ul>
 * Each sample is lit first, then tinted by the axis gradients in X, Y, Z order, then by
 * depth.
 *
 * <p>Both take a contrast, which remaps the 0..1 position as
 * {@code clamp((t - 0.5) * contrast + 0.5)} before blending: it scales the slope around
 * the middle without changing the maximum, which {@code strength} sets. Values above 1
 * make small offsets more visible but clip both ends to flat 0 or 1; values below 1
 * soften the gradient.
 *
 * <p>Edge lines ({@link #withEdges}, off by default) are blended in last, over the
 * tints, where neighboring samples are not on the same surface: at creases sharper than
 * {@value #CREASE_DEGREES} degrees, at steps between parallel faces (such as legs set in
 * from a seat edge), and, if {@link EdgeOutline} asks for it, around the silhouette.
 */
public final class SpriteExporter implements Exporter {

    /** Each output pixel is the average of SUPERSAMPLE x SUPERSAMPLE samples (anti-aliasing). */
    private static final int SUPERSAMPLE = 2;

    private static final double DIFFUSE = 0.7;
    /** How far the light points down from horizontal, in degrees. */
    private static final double LIGHT_PITCH = 45;

    /** Neighboring faces meeting at a sharper angle than this get an edge line. */
    private static final double CREASE_DEGREES = 40;
    private static final double CREASE_COS = Math.cos(Math.toRadians(CREASE_DEGREES));
    /**
     * Neighboring samples farther than this many sample widths from each other's plane
     * are on different surfaces. Below 1, so a one-sample step is caught; above 0, so
     * the shallow angle between facets of a curved shape is not.
     */
    private static final double STEP_SAMPLES = 0.5;

    private static final Tint NO_TINT = new Tint(new double[] {0, 0, 0}, 0, 1);
    private static final Edges NO_EDGES = new Edges(new double[] {0, 0, 0}, 0, 1, EdgeOutline.NONE);

    private final int size;
    private final List<ViewAngle> angles;
    private final Map<GradientAxis, Tint> axisGradients;
    private final Tint depthShading;
    private final Edges edges;
    /** 0 keeps anti-aliased alpha; otherwise the coverage a pixel needs to be opaque. */
    private final double alphaCutoff;
    private final AmbientCube ambient;

    /**
     * Axis gradients, depth shading, edges and the alpha cutoff start off; turn them on
     * with {@link #withAxisGradient}, {@link #withDepthShading}, {@link #withEdges} and
     * {@link #withAlphaCutoff}.
     *
     * @param size   width and height of each sprite, in pixels
     * @param angles one sprite is written per angle
     */
    public SpriteExporter(int size, List<ViewAngle> angles) {
        this(size, angles, new EnumMap<>(GradientAxis.class), NO_TINT, NO_EDGES, 0, AmbientCube.DEFAULT);
    }

    private SpriteExporter(int size, List<ViewAngle> angles, Map<GradientAxis, Tint> axisGradients,
            Tint depthShading, Edges edges, double alphaCutoff, AmbientCube ambient) {
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive: " + size);
        }
        if (angles.isEmpty()) {
            throw new IllegalArgumentException("at least one angle is needed");
        }
        this.size = size;
        this.angles = List.copyOf(angles);
        this.axisGradients = new EnumMap<>(GradientAxis.class);
        this.axisGradients.putAll(axisGradients);
        this.depthShading = depthShading;
        this.edges = edges;
        this.alphaCutoff = alphaCutoff;
        this.ambient = Objects.requireNonNull(ambient, "ambient");
    }

    /**
     * Returns a copy with a different ambient light, which fills in the sides the main
     * light does not reach. The default is {@link AmbientCube#DEFAULT};
     * {@link AmbientCube#uniform} gives the same light from every side.
     */
    public SpriteExporter withAmbient(AmbientCube ambient) {
        return new SpriteExporter(size, angles, axisGradients, depthShading, edges, alphaCutoff, ambient);
    }

    /** {@link #withAxisGradient(GradientAxis, Color, double, double)} with contrast 1. */
    public SpriteExporter withAxisGradient(GradientAxis axis, Color color, double strength) {
        return withAxisGradient(axis, color, strength, 1);
    }

    /**
     * Returns a copy that tints surfaces toward {@code color} along a world axis, as
     * {@link GradientAxis} describes. Replaces any earlier gradient on the same axis.
     *
     * @param color    tint color; its alpha is ignored
     * @param strength 0 turns this axis off, 1 makes the far end exactly {@code color}
     * @param contrast how much a change in position changes the tint, around the
     *                 middle of the axis; 1 is linear, 3 makes small offsets 3 times
     *                 as visible. High values flatten both ends (see class doc)
     */
    public SpriteExporter withAxisGradient(GradientAxis axis, Color color, double strength, double contrast) {
        Map<GradientAxis, Tint> gradients = new EnumMap<>(GradientAxis.class);
        gradients.putAll(axisGradients);
        gradients.put(axis, Tint.of(color, strength, contrast));
        return new SpriteExporter(size, angles, gradients, depthShading, edges, alphaCutoff, ambient);
    }

    /** {@link #withDepthShading(Color, double, double)} with contrast 1. */
    public SpriteExporter withDepthShading(Color color, double strength) {
        return withDepthShading(color, strength, 1);
    }

    /**
     * Returns a copy that blends surfaces toward {@code color} the farther they are from
     * the camera. The nearest point of the bounding sphere keeps its own color; the
     * farthest is blended by {@code strength}.
     *
     * <p>The model usually fills only the middle of the sphere's depth range, so with
     * contrast 1 nearby parallel faces differ very little; about 3 is a good start.
     *
     * @param color    color far surfaces fade toward; its alpha is ignored
     * @param strength 0 turns depth shading off, 1 makes the farthest point exactly {@code color}
     * @param contrast how much a change in depth changes the tint, around the sphere
     *                 center; 1 is linear. High values flatten the nearest and
     *                 farthest parts (see class doc)
     */
    public SpriteExporter withDepthShading(Color color, double strength, double contrast) {
        return new SpriteExporter(size, angles, axisGradients, Tint.of(color, strength, contrast),
                edges, alphaCutoff, ambient);
    }

    /** {@link #withEdges(Color, int, double, EdgeOutline)} at full strength, without a silhouette line. */
    public SpriteExporter withEdges(Color color, int thickness) {
        return withEdges(color, thickness, 1, EdgeOutline.NONE);
    }

    /** {@link #withEdges(Color, int, double, EdgeOutline)} without a silhouette line. */
    public SpriteExporter withEdges(Color color, int thickness, double strength) {
        return withEdges(color, thickness, strength, EdgeOutline.NONE);
    }

    /**
     * Returns a copy that draws edge lines at creases and at steps between faces, and
     * around the silhouette as {@code outline} says.
     *
     * <p>Strength only blends colors; transparency still comes from coverage and the
     * alpha cutoff, so it does not make edges semi-transparent.
     *
     * @param color     line color; its alpha is ignored
     * @param thickness line width in output pixels; 0 turns edges off
     * @param strength  0..1: how much the line color replaces the surface color
     *                  under it; 1 paints the line solid
     * @param outline   how to draw the silhouette line
     */
    public SpriteExporter withEdges(Color color, int thickness, double strength, EdgeOutline outline) {
        if (thickness < 0) {
            throw new IllegalArgumentException("thickness must not be negative: " + thickness);
        }
        if (!(strength >= 0 && strength <= 1)) {
            throw new IllegalArgumentException("strength must be between 0 and 1: " + strength);
        }
        Edges newEdges = new Edges(
                new double[] {color.getRed() / 255.0, color.getGreen() / 255.0, color.getBlue() / 255.0},
                thickness, strength, Objects.requireNonNull(outline, "outline"));
        return new SpriteExporter(size, angles, axisGradients, depthShading, newEdges, alphaCutoff, ambient);
    }

    /**
     * Returns a copy with hard edges for pixel art: a pixel whose share of covered
     * samples reaches {@code cutoff} becomes fully opaque, any other becomes fully
     * transparent. Colors are unaffected, since they average covered samples only.
     *
     * @param cutoff coverage needed to be opaque, such as 0.5; 0 keeps the
     *               anti-aliased (semi-transparent) edges
     */
    public SpriteExporter withAlphaCutoff(double cutoff) {
        if (!(cutoff >= 0 && cutoff <= 1)) {
            throw new IllegalArgumentException("cutoff must be between 0 and 1: " + cutoff);
        }
        return new SpriteExporter(size, angles, axisGradients, depthShading, edges, cutoff, ambient);
    }

    /** Writes one PNG per angle into the directory {@code out}, named by {@link ViewAngle#fileName()}. */
    @Override
    public void export(Mesh mesh, Path out) throws IOException {
        Files.createDirectories(out);
        List<BufferedImage> images = renderAll(mesh);
        for (int i = 0; i < angles.size(); i++) {
            writePng(images.get(i), out.resolve(angles.get(i).fileName() + ".png"));
        }
    }

    /** Renders one image per angle, in the order of the angles, without writing files. */
    public List<BufferedImage> renderAll(Mesh mesh) {
        Bounds bounds = Bounds.of(mesh.positions());
        List<BufferedImage> images = new ArrayList<>();
        for (ViewAngle angle : angles) {
            images.add(render(mesh, bounds, angle));
        }
        return images;
    }

    static void writePng(BufferedImage image, Path file) throws IOException {
        if (!ImageIO.write(image, "png", file.toFile())) {
            throw new IOException("no PNG writer available");
        }
    }

    private BufferedImage render(Mesh mesh, Bounds bounds, ViewAngle angle) {
        Camera camera = Camera.orbit(angle);
        double[] toLight = towardLight(angle);
        int samples = size * SUPERSAMPLE;
        double scale = samples / 2.0 / bounds.radius();

        float[] positions = mesh.positions();
        float[] normals = mesh.normals();
        float[] colors = mesh.colors();
        int vertexCount = mesh.vertexCount();

        // Project every vertex once: screen x/y in samples (y down), depth (larger is
        // nearer the camera), and its brightness (ambient cube plus Lambert), which scales the mesh's
        // vertex colors.
        double[] sx = new double[vertexCount];
        double[] sy = new double[vertexCount];
        double[] depth = new double[vertexCount];
        double[] light = new double[vertexCount];
        for (int v = 0; v < vertexCount; v++) {
            int i = v * 3;
            double x = positions[i] - bounds.cx();
            double y = positions[i + 1] - bounds.cy();
            double z = positions[i + 2] - bounds.cz();
            sx[v] = samples / 2.0 + camera.right(x, y, z) * scale;
            sy[v] = samples / 2.0 - camera.up(x, y, z) * scale;
            depth[v] = camera.back(x, y, z);

            double lambert = Math.max(0,
                    normals[i] * toLight[0] + normals[i + 1] * toLight[1] + normals[i + 2] * toLight[2]);
            double ambientLight = ambient.at(
                    camera.right(normals[i], normals[i + 1], normals[i + 2]),
                    camera.up(normals[i], normals[i + 1], normals[i + 2]),
                    camera.back(normals[i], normals[i + 1], normals[i + 2]));
            light[v] = ambientLight + DIFFUSE * lambert;
        }

        // Per sample: nearest depth, its lit color (r, g, b), world position and normal.
        int sampleCount = samples * samples;
        double[] zBuffer = new double[sampleCount];
        Arrays.fill(zBuffer, Double.NEGATIVE_INFINITY);
        double[] lit = new double[sampleCount * 3];
        double[] world = new double[sampleCount * 3];
        double[] normal = new double[sampleCount * 3];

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
                        double brightness = wa * light[a] + wb * light[b] + wc * light[c];
                        for (int k = 0; k < 3; k++) {
                            double albedo = wa * colors[a * 3 + k]
                                    + wb * colors[b * 3 + k] + wc * colors[c * 3 + k];
                            lit[index * 3 + k] = albedo * brightness;
                            world[index * 3 + k] = wa * positions[a * 3 + k]
                                    + wb * positions[b * 3 + k] + wc * positions[c * 3 + k];
                            normal[index * 3 + k] = wa * normals[a * 3 + k]
                                    + wb * normals[b * 3 + k] + wc * normals[c * 3 + k];
                        }
                    }
                }
            }
        }
        boolean[] edgeMask = edges.thickness() > 0
                ? findEdges(zBuffer, world, normal, samples, 2 * bounds.radius() / samples)
                : null;
        return downsample(zBuffer, lit, world, edgeMask, samples, bounds);
    }

    /**
     * Marks samples on edge lines.
     *
     * <p>Inside the model, every pair of side-by-side samples on different surfaces marks
     * both samples, giving a line 2 samples (1 pixel) wide centered on the boundary,
     * which is then widened to the requested thickness. The silhouette line follows
     * {@link EdgeOutline}: CENTERED treats the model/background boundary the same way;
     * INSIDE marks the covered samples within the line width of the background. Except
     * for CENTERED, nothing outside the model is marked.
     *
     * @param sampleWidth world size of one sample
     */
    private boolean[] findEdges(double[] zBuffer, double[] world, double[] normal,
            int samples, double sampleWidth) {
        double stepTolerance = STEP_SAMPLES * sampleWidth;
        boolean centered = edges.outline() == EdgeOutline.CENTERED;
        boolean[] covered = new boolean[samples * samples];
        for (int i = 0; i < covered.length; i++) {
            covered[i] = zBuffer[i] != Double.NEGATIVE_INFINITY;
        }

        boolean[] mask = new boolean[samples * samples];
        for (int y = 0; y < samples; y++) {
            for (int x = 0; x < samples; x++) {
                int i = y * samples + x;
                // Right and lower neighbors, so each pair is checked once.
                if (x + 1 < samples) {
                    markIfBoundary(i, i + 1, covered, world, normal, stepTolerance, centered, mask);
                }
                if (y + 1 < samples) {
                    markIfBoundary(i, i + samples, covered, world, normal, stepTolerance, centered, mask);
                }
            }
        }
        // Base lines are 2 samples wide; each extra pixel of thickness adds
        // SUPERSAMPLE samples, half on each side.
        int radius = (edges.thickness() - 1) * SUPERSAMPLE / 2;
        if (radius > 0) {
            mask = dilate(mask, samples, radius);
        }

        if (edges.outline() == EdgeOutline.INSIDE) {
            boolean[] background = new boolean[covered.length];
            for (int i = 0; i < covered.length; i++) {
                background[i] = !covered[i];
            }
            boolean[] nearBackground = dilate(background, samples, edges.thickness() * SUPERSAMPLE);
            for (int i = 0; i < mask.length; i++) {
                mask[i] |= nearBackground[i];
            }
        }
        if (!centered) {
            for (int i = 0; i < mask.length; i++) {
                mask[i] &= covered[i];
            }
        }
        return mask;
    }

    private static void markIfBoundary(int i, int j, boolean[] covered, double[] world,
            double[] normal, double stepTolerance, boolean silhouette, boolean[] mask) {
        boolean boundary = covered[i] != covered[j]
                ? silhouette
                : covered[i] && differentSurface(i, j, world, normal, stepTolerance);
        if (boundary) {
            mask[i] = true;
            mask[j] = true;
        }
    }

    /**
     * Two covered samples are on different surfaces if their normals differ by more than
     * the crease angle, or if either lies off the other's plane by more than the tolerance.
     */
    private static boolean differentSurface(int i, int j, double[] world, double[] normal,
            double stepTolerance) {
        double[] ni = unit(normal, i);
        double[] nj = unit(normal, j);
        if (ni[0] * nj[0] + ni[1] * nj[1] + ni[2] * nj[2] < CREASE_COS) {
            return true;
        }
        double dx = world[j * 3] - world[i * 3];
        double dy = world[j * 3 + 1] - world[i * 3 + 1];
        double dz = world[j * 3 + 2] - world[i * 3 + 2];
        return Math.abs(ni[0] * dx + ni[1] * dy + ni[2] * dz) > stepTolerance
                || Math.abs(nj[0] * dx + nj[1] * dy + nj[2] * dz) > stepTolerance;
    }

    private static double[] unit(double[] vectors, int index) {
        double x = vectors[index * 3];
        double y = vectors[index * 3 + 1];
        double z = vectors[index * 3 + 2];
        double length = Math.sqrt(x * x + y * y + z * z);
        return length > 0 ? new double[] {x / length, y / length, z / length} : new double[] {0, 0, 0};
    }

    /** Grows the marked area by {@code radius} samples in every direction (a square). */
    private static boolean[] dilate(boolean[] mask, int samples, int radius) {
        boolean[] horizontal = new boolean[mask.length];
        for (int y = 0; y < samples; y++) {
            for (int x = 0; x < samples; x++) {
                if (!mask[y * samples + x]) {
                    continue;
                }
                for (int k = Math.max(0, x - radius); k <= Math.min(samples - 1, x + radius); k++) {
                    horizontal[y * samples + k] = true;
                }
            }
        }
        boolean[] result = new boolean[mask.length];
        for (int y = 0; y < samples; y++) {
            for (int x = 0; x < samples; x++) {
                if (!horizontal[y * samples + x]) {
                    continue;
                }
                for (int k = Math.max(0, y - radius); k <= Math.min(samples - 1, y + radius); k++) {
                    result[k * samples + x] = true;
                }
            }
        }
        return result;
    }

    /**
     * Colors each sample, then averages each SUPERSAMPLE x SUPERSAMPLE block. Uncovered
     * samples are transparent, unless an edge line passes over them.
     *
     * @param edgeMask samples painted in the edge color, or {@code null} for no edges
     */
    private BufferedImage downsample(double[] zBuffer, double[] lit, double[] world,
            boolean[] edgeMask, int samples, Bounds bounds) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        double[] color = new double[3];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int covered = 0;
                double[] sum = new double[3];
                for (int dy = 0; dy < SUPERSAMPLE; dy++) {
                    for (int dx = 0; dx < SUPERSAMPLE; dx++) {
                        int index = (y * SUPERSAMPLE + dy) * samples + (x * SUPERSAMPLE + dx);
                        boolean onModel = zBuffer[index] != Double.NEGATIVE_INFINITY;
                        boolean onEdge = edgeMask != null && edgeMask[index];
                        if (onModel) {
                            shade(index, zBuffer, lit, world, bounds, color);
                            if (onEdge) {
                                double s = edges.strength();
                                for (int ch = 0; ch < 3; ch++) {
                                    color[ch] = color[ch] * (1 - s) + edges.rgb()[ch] * s;
                                }
                            }
                        } else if (onEdge) {
                            // Outer half of a CENTERED outline: nothing to blend with.
                            System.arraycopy(edges.rgb(), 0, color, 0, 3);
                        } else {
                            continue;
                        }
                        covered++;
                        for (int ch = 0; ch < 3; ch++) {
                            sum[ch] += color[ch];
                        }
                    }
                }
                if (covered == 0) {
                    continue;
                }
                double coverage = (double) covered / (SUPERSAMPLE * SUPERSAMPLE);
                int alpha;
                if (alphaCutoff == 0) {
                    alpha = (int) Math.round(255 * coverage);
                } else if (coverage >= alphaCutoff) {
                    alpha = 255;
                } else {
                    continue;
                }
                int r = channel(sum[0] / covered);
                int g = channel(sum[1] / covered);
                int b = channel(sum[2] / covered);
                image.setRGB(x, y, alpha << 24 | r << 16 | g << 8 | b);
            }
        }
        return image;
    }

    /** Final color of one covered sample, written into {@code out}. */
    private void shade(int index, double[] zBuffer, double[] lit, double[] world,
            Bounds bounds, double[] out) {
        System.arraycopy(lit, index * 3, out, 0, 3);
        for (Map.Entry<GradientAxis, Tint> entry : axisGradients.entrySet()) {
            double amount = bounds.along(entry.getKey(),
                    world[index * 3], world[index * 3 + 1], world[index * 3 + 2]);
            entry.getValue().apply(amount, out);
        }
        // Depth runs from +radius (nearest) to -radius (farthest) around the sphere
        // center; map it to 0 (near) .. 1 (far).
        double far = (bounds.radius() - zBuffer[index]) / (2 * bounds.radius());
        depthShading.apply(far, out);
    }

    /** Twice the signed area of triangle (a, b, p). */
    private static double edge(double ax, double ay, double bx, double by, double px, double py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }

    private static int channel(double value) {
        return (int) Math.round(Math.min(1, Math.max(0, value)) * 255);
    }

    private static double clamp01(double value) {
        return Math.min(1, Math.max(0, value));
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

    /**
     * Edge line color (r, g, b in 0..1), width in output pixels (0 means no edges),
     * blend strength and silhouette style.
     */
    private record Edges(double[] rgb, int thickness, double strength, EdgeOutline outline) {}

    /**
     * Blends a color toward {@code rgb} by {@code strength} times an amount in 0..1,
     * after remapping the amount by {@code contrast} around 0.5.
     */
    private record Tint(double[] rgb, double strength, double contrast) {

        static Tint of(Color color, double strength, double contrast) {
            if (!(strength >= 0 && strength <= 1)) {
                throw new IllegalArgumentException("strength must be between 0 and 1: " + strength);
            }
            if (!(contrast > 0) || !Double.isFinite(contrast)) {
                throw new IllegalArgumentException("contrast must be positive and finite: " + contrast);
            }
            return new Tint(new double[] {
                color.getRed() / 255.0, color.getGreen() / 255.0, color.getBlue() / 255.0
            }, strength, contrast);
        }

        void apply(double amount, double[] color) {
            double remapped = clamp01((clamp01(amount) - 0.5) * contrast + 0.5);
            double blend = strength * remapped;
            for (int ch = 0; ch < 3; ch++) {
                color[ch] = color[ch] * (1 - blend) + rgb[ch] * blend;
            }
        }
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

    /**
     * Axis-aligned bounding box of the mesh, plus a sphere centered on the box center
     * that contains every vertex.
     */
    private record Bounds(double[] min, double[] max, double cx, double cy, double cz, double radius) {

        static Bounds of(float[] positions) {
            if (positions.length == 0) {
                return new Bounds(new double[] {-1, -1, -1}, new double[] {1, 1, 1}, 0, 0, 0, 1);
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
            return new Bounds(min, max, cx, cy, cz, radius > 0 ? radius : 1);
        }

        /** Where a world point sits along {@code axis}, 0..1 as {@link GradientAxis} defines. */
        double along(GradientAxis axis, double x, double y, double z) {
            return switch (axis) {
                case X -> fraction(Math.abs(x - cx), (max[0] - min[0]) / 2);
                case Y -> fraction(max[1] - y, max[1] - min[1]);
                case Z -> fraction(max[2] - z, max[2] - min[2]);
            };
        }

        /** {@code part / whole}, or 0 when the box is flat along this axis. */
        private static double fraction(double part, double whole) {
            return whole > 0 ? part / whole : 0;
        }
    }
}
