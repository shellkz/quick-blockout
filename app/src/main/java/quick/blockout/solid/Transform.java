package quick.blockout.solid;

/**
 * Scale, then rotate, then translate. The rotation is given in degrees about the world
 * axes, applied X first, then Y, then Z: {@code p' = Rz * Ry * Rx * (scale * p) + t}.
 * Positive angles turn counter-clockwise seen from the positive end of the axis (the
 * right-hand rule). A negative scale factor mirrors; an odd number of them turns
 * faces inside out, which {@link #flipsWinding()} reports so the corners can be
 * reversed. Scale factors must not be 0.
 *
 * <p>Package-private: a shape's placement is changed only through its own operations
 * ({@link Primitive#translate}, {@link Primitive#setPosition},
 * {@link Primitive#setRotation} and the same on {@link Group}), so this representation
 * can change without affecting outside code.
 */
record Transform(double tx, double ty, double tz, double rx, double ry, double rz,
        double sx, double sy, double sz) {

    static final Transform IDENTITY = new Transform(0, 0, 0, 0, 0, 0, 1, 1, 1);

    public Transform {
        for (double v : new double[] {tx, ty, tz, rx, ry, rz}) {
            if (!Double.isFinite(v)) {
                throw new IllegalArgumentException("translation and rotation must be finite");
            }
        }
        for (double v : new double[] {sx, sy, sz}) {
            if (v == 0 || !Double.isFinite(v)) {
                throw new IllegalArgumentException("scale must be non-zero and finite");
            }
        }
    }

    /** This transform followed by a move of (dx, dy, dz). */
    Transform translate(double dx, double dy, double dz) {
        return new Transform(tx + dx, ty + dy, tz + dz, rx, ry, rz, sx, sy, sz);
    }

    /** This transform with its translation replaced by (x, y, z). */
    Transform withTranslation(double x, double y, double z) {
        return new Transform(x, y, z, rx, ry, rz, sx, sy, sz);
    }

    /** This transform with its rotation replaced by (x, y, z) degrees. */
    Transform withRotation(double x, double y, double z) {
        return new Transform(tx, ty, tz, x, y, z, sx, sy, sz);
    }

    /** A mirror across the plane through the origin square to {@code axis} (0 x, 1 y, 2 z). */
    static Transform mirror(int axis) {
        return new Transform(0, 0, 0, 0, 0, 0, axis == 0 ? -1 : 1, axis == 1 ? -1 : 1,
                axis == 2 ? -1 : 1);
    }

    /**
     * Whether this transform mirrors, so a face's corners, counter-clockwise from
     * outside before, run clockwise after and must be reversed.
     */
    boolean flipsWinding() {
        return sx * sy * sz < 0;
    }

    /** The point {@code p} {x, y, z} moved by this transform, as a new array. */
    double[] apply(double[] p) {
        double x = p[0] * sx;
        double y = p[1] * sy;
        double z = p[2] * sz;

        double c = cos(rx);
        double s = sin(rx);
        double t = y * c - z * s;
        z = y * s + z * c;
        y = t;

        c = cos(ry);
        s = sin(ry);
        t = z * s + x * c;
        z = z * c - x * s;
        x = t;

        c = cos(rz);
        s = sin(rz);
        t = x * c - y * s;
        y = x * s + y * c;
        x = t;

        return new double[] {x + tx, y + ty, z + tz};
    }

    // Exact for multiples of 90 degrees, so a shape turned a quarter keeps exact
    // coordinates and lines up with unturned neighbors (no 6e-17 slivers in CSG).
    private static double cos(double degrees) {
        double r = Math.IEEEremainder(degrees, 360);
        if (r == 90 || r == -90) {
            return 0;
        }
        return Math.cos(Math.toRadians(r));
    }

    private static double sin(double degrees) {
        double r = Math.IEEEremainder(degrees, 360);
        if (r == 180 || r == -180) {
            return 0;
        }
        return Math.sin(Math.toRadians(r));
    }
}
