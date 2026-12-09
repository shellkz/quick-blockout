package quick.blockout.solid;

/**
 * Scale, then translate: {@code p' = scale * p + translation}, per axis.
 * Scale factors must be positive (a negative one would turn the mesh inside out).
 *
 * <p>Package-private: a shape's placement is changed only through its own operations
 * ({@link Primitive#translate}, {@link Primitive#setPosition}), so this representation
 * can change (for example to a matrix, for rotation) without affecting outside code.
 */
record Transform(double tx, double ty, double tz, double sx, double sy, double sz) {

    static final Transform IDENTITY = new Transform(0, 0, 0, 1, 1, 1);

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

    /** This transform followed by a move of (dx, dy, dz). */
    Transform translate(double dx, double dy, double dz) {
        return new Transform(tx + dx, ty + dy, tz + dz, sx, sy, sz);
    }

    /** This transform with its translation replaced by (x, y, z); the scale is kept. */
    Transform withTranslation(double x, double y, double z) {
        return new Transform(x, y, z, sx, sy, sz);
    }

    /** The point {@code p} {x, y, z} moved by this transform, as a new array. */
    double[] apply(double[] p) {
        return new double[] {p[0] * sx + tx, p[1] * sy + ty, p[2] * sz + tz};
    }
}
