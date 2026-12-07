package quick.blockout.solid;

import java.awt.Color;
import java.util.Objects;
import quick.blockout.mesh.Mesh;

/**
 * A cylinder made of flat sides, centered on the origin in local space, running along
 * {@link Axis} (Y, standing up, by default).
 *
 * <p>The two ends can have different radii: a top radius of 0 makes a cone, and few
 * segments make a prism (3 for a triangular prism, 6 for a hexagonal one). The "bottom"
 * end is at the negative end of the axis. Radii are to the corners.
 */
public final class Cylinder extends Primitive {

    private final double bottomRadius;
    private final double topRadius;
    private final double height;
    private final int segments;
    private final Axis axis;

    /** A standing cylinder. */
    public Cylinder(double radius, double height, int segments) {
        this(radius, radius, height, segments, Axis.Y, Transform.IDENTITY);
    }

    /** A cylinder lying along {@code axis}; {@code height} is its length along that axis. */
    public Cylinder(double radius, double height, int segments, Axis axis) {
        this(radius, radius, height, segments, axis, Transform.IDENTITY);
    }

    public Cylinder(double bottomRadius, double topRadius, double height, int segments,
            Axis axis, Transform transform) {
        this(bottomRadius, topRadius, height, segments, axis, transform, DEFAULT_COLOR);
    }

    private Cylinder(double bottomRadius, double topRadius, double height, int segments,
            Axis axis, Transform transform, Color color) {
        super(transform, color);
        if (!(bottomRadius >= 0 && topRadius >= 0) || !Double.isFinite(bottomRadius)
                || !Double.isFinite(topRadius)) {
            throw new IllegalArgumentException("radii must be zero or more and finite");
        }
        if (bottomRadius == 0 && topRadius == 0) {
            throw new IllegalArgumentException("at least one radius must be positive");
        }
        if (!(height > 0) || !Double.isFinite(height)) {
            throw new IllegalArgumentException("height must be positive and finite");
        }
        if (segments < 3) {
            throw new IllegalArgumentException("segments must be at least 3: " + segments);
        }
        this.bottomRadius = bottomRadius;
        this.topRadius = topRadius;
        this.height = height;
        this.segments = segments;
        this.axis = Objects.requireNonNull(axis, "axis");
    }

    public double bottomRadius() {
        return bottomRadius;
    }

    public double topRadius() {
        return topRadius;
    }

    public double height() {
        return height;
    }

    public int segments() {
        return segments;
    }

    public Axis axis() {
        return axis;
    }

    /** A copy of this cylinder moved by (dx, dy, dz). */
    @Override
    public Cylinder translated(double dx, double dy, double dz) {
        return new Cylinder(bottomRadius, topRadius, height, segments, axis,
                transform().translate(dx, dy, dz), color());
    }

    @Override
    public Cylinder withColor(Color color) {
        return new Cylinder(bottomRadius, topRadius, height, segments, axis, transform(), color);
    }

    @Override
    protected Mesh localMesh() {
        // Built standing on Y, then turned to the axis. Starting half a segment round
        // puts a flat side, not a corner, toward +x; with 4 segments the sides line up
        // with the axes like a box.
        double[][] bottom = new double[segments][];
        double[][] top = new double[segments][];
        for (int i = 0; i < segments; i++) {
            double angle = Math.PI / segments + 2 * Math.PI * i / segments;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            bottom[i] = axis.fromY(bottomRadius * cos, -height / 2, bottomRadius * sin);
            top[i] = axis.fromY(topRadius * cos, height / 2, topRadius * sin);
        }

        FaceList faces = new FaceList();
        for (int i = 0; i < segments; i++) {
            int next = (i + 1) % segments;
            faces.add(bottom[i], top[i], top[next], bottom[next]);
        }
        // Ends; a zero radius collapses an end to a point, which FaceList drops.
        faces.add(bottom);
        double[][] reversedTop = new double[segments][];
        for (int i = 0; i < segments; i++) {
            reversedTop[i] = top[segments - 1 - i];
        }
        faces.add(reversedTop);
        return faces.toMesh();
    }

    @Override
    public String toString() {
        return "Cylinder[r=" + bottomRadius + ".." + topRadius + ", h=" + height
                + ", segments=" + segments + ", axis=" + axis + ", " + transform() + "]";
    }
}
