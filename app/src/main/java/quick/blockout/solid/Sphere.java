package quick.blockout.solid;

import java.awt.Color;
import quick.blockout.mesh.Mesh;

/**
 * A UV sphere made of flat faces, centered on the origin in local space: {@code segments}
 * slices around the Y axis (like longitude) and {@code rings} bands from the top pole to
 * the bottom one (like latitude). The radius is to the corners, as with {@link Cylinder}.
 *
 * <p>The default 12 x 6 turns 30 degrees from face to face, under the sprite edge
 * threshold, so a smooth-looking ball gets no outlines inside it; fewer segments (say
 * 8 x 4) give a chunkier, outlined look.
 */
public final class Sphere extends Primitive {

    public static final int DEFAULT_SEGMENTS = 12;
    public static final int DEFAULT_RINGS = 6;

    private final double radius;
    private final int segments;
    private final int rings;

    /** A 12 x 6 sphere. */
    public Sphere(double radius) {
        this(radius, DEFAULT_SEGMENTS, DEFAULT_RINGS);
    }

    /** A sphere with {@code segments / 2} rings, so its faces are roughly square. */
    public Sphere(double radius, int segments) {
        this(radius, segments, Math.max(2, segments / 2));
    }

    public Sphere(double radius, int segments, int rings) {
        this(radius, segments, rings, Transform.IDENTITY);
    }

    public Sphere(double radius, int segments, int rings, Transform transform) {
        this(radius, segments, rings, transform, DEFAULT_COLOR);
    }

    private Sphere(double radius, int segments, int rings, Transform transform, Color color) {
        super(transform, color);
        if (!(radius > 0) || !Double.isFinite(radius)) {
            throw new IllegalArgumentException("radius must be positive and finite");
        }
        if (segments < 3) {
            throw new IllegalArgumentException("segments must be at least 3: " + segments);
        }
        if (rings < 2) {
            throw new IllegalArgumentException("rings must be at least 2: " + rings);
        }
        this.radius = radius;
        this.segments = segments;
        this.rings = rings;
    }

    public double radius() {
        return radius;
    }

    public int segments() {
        return segments;
    }

    public int rings() {
        return rings;
    }

    /** A copy of this sphere moved by (dx, dy, dz). */
    @Override
    public Sphere translated(double dx, double dy, double dz) {
        return new Sphere(radius, segments, rings, transform().translate(dx, dy, dz), color());
    }

    @Override
    public Sphere withColor(Color color) {
        return new Sphere(radius, segments, rings, transform(), color);
    }

    @Override
    protected Mesh localMesh() {
        // ring[j][i]: j = 0 is the top pole, j = rings the bottom one; all points of a
        // pole coincide, and FaceList turns the quads touching it into triangles.
        // Starting half a segment round puts a flat side toward +x and +z, as in Cylinder.
        double[][][] ring = new double[rings + 1][segments][];
        for (int j = 0; j <= rings; j++) {
            double polar = Math.PI * j / rings;
            double y = radius * Math.cos(polar);
            double r = radius * Math.sin(polar);
            for (int i = 0; i < segments; i++) {
                double angle = Math.PI / segments + 2 * Math.PI * i / segments;
                ring[j][i] = new double[] {r * Math.cos(angle), y, r * Math.sin(angle)};
            }
        }

        FaceList faces = new FaceList();
        for (int j = 0; j < rings; j++) {
            double[][] upper = ring[j];
            double[][] lower = ring[j + 1];
            for (int i = 0; i < segments; i++) {
                int next = (i + 1) % segments;
                faces.add(lower[i], upper[i], upper[next], lower[next]);
            }
        }
        return faces.toMesh();
    }

    @Override
    public String toString() {
        return "Sphere[r=" + radius + ", " + segments + " x " + rings + ", " + transform() + "]";
    }
}
