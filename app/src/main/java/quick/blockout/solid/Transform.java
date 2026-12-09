package quick.blockout.solid;

/**
 * Scale, then translate: {@code p' = scale * p + translation}, per axis.
 * Scale factors must be positive (a negative one would turn the mesh inside out).
 */
public record Transform(double tx, double ty, double tz, double sx, double sy, double sz) {

    public static final Transform IDENTITY = new Transform(0, 0, 0, 1, 1, 1);

    public Transform {
        for (double v : new double[] {tx, ty, tz}) {
            if (!Double.isFinite(v)) {
                throw new IllegalArgumentException("translation must be finite");
            }
        }
        for (double v : new double[] {sx, sy, sz}) {
            if (!(v > 0) || !Double.isFinite(v)) {
                throw new IllegalArgumentException("scale must be positive and finite");
            }
        }
    }

    public static Transform translation(double x, double y, double z) {
        return IDENTITY.translate(x, y, z);
    }

    public static Transform scaling(double x, double y, double z) {
        return IDENTITY.scale(x, y, z);
    }

    /** This transform followed by a move of (dx, dy, dz). */
    public Transform translate(double dx, double dy, double dz) {
        return new Transform(tx + dx, ty + dy, tz + dz, sx, sy, sz);
    }

    /** This transform followed by a scale about the origin. */
    public Transform scale(double fx, double fy, double fz) {
        return new Transform(tx * fx, ty * fy, tz * fz, sx * fx, sy * fy, sz * fz);
    }

    /** This transform with its translation replaced by (x, y, z); the scale is kept. */
    public Transform withTranslation(double x, double y, double z) {
        return new Transform(x, y, z, sx, sy, sz);
    }

    /** The point {@code p} {x, y, z} moved by this transform, as a new array. */
    public double[] apply(double[] p) {
        return new double[] {p[0] * sx + tx, p[1] * sy + ty, p[2] * sz + tz};
    }
}
