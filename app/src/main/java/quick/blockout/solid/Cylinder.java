package quick.blockout.solid;

/**
 * A cylinder made of flat sides, centered on the origin in local space, standing along
 * Y. To lay it down, rotate it ({@link #setRotation}).
 *
 * <p>The two ends can have different radii: a top radius of 0 makes a cone, and few
 * segments make a prism (3 for a triangular prism, 6 for a hexagonal one). The "bottom"
 * end is at -y before any rotation. Radii are to the corners.
 */
public final class Cylinder extends Primitive {

    private final double bottomRadius;
    private final double topRadius;
    private final double height;
    private final int segments;

    /** A standing cylinder. */
    public Cylinder(double radius, double height, int segments) {
        this(radius, radius, height, segments);
    }

    /** A tapered cylinder (a cone if one radius is 0). */
    public Cylinder(double bottomRadius, double topRadius, double height, int segments) {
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
    }

    /**
     * A cylinder (tapered if the radii differ) whose bottom end is centered on
     * {@code from} and top end on {@code to}; the ends are square to the line between them.
     */
    public static Cylinder between(double[] from, double[] to, double bottomRadius,
            double topRadius, int segments) {
        Cylinder cylinder = new Cylinder(bottomRadius, topRadius, length(from, to), segments);
        cylinder.placeAlong(from, to);
        return cylinder;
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

    @Override
    public Cylinder copy() {
        return withStateOf(new Cylinder(bottomRadius, topRadius, height, segments));
    }

    @Override
    FaceList localFaces() {
        // Starting half a segment round
        // puts a flat side, not a corner, toward +x; with 4 segments the sides line up
        // with the axes like a box.
        double[][] bottom = new double[segments][];
        double[][] top = new double[segments][];
        for (int i = 0; i < segments; i++) {
            double angle = Math.PI / segments + 2 * Math.PI * i / segments;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            bottom[i] = new double[] {bottomRadius * cos, -height / 2, bottomRadius * sin};
            top[i] = new double[] {topRadius * cos, height / 2, topRadius * sin};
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
        return faces;
    }

    @Override
    public String toString() {
        return "Cylinder[r=" + bottomRadius + ".." + topRadius + ", h=" + height
                + ", segments=" + segments + ", " + stateText() + "]";
    }
}
