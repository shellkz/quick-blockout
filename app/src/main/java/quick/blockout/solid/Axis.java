package quick.blockout.solid;

/** A world axis, used to point shapes such as {@link Cylinder}. */
public enum Axis {
    X, Y, Z;

    /**
     * Turns a point built with this axis standing in for Y. The mapping is a rotation
     * (a cyclic swap of coordinates), so faces keep their winding.
     */
    double[] fromY(double x, double y, double z) {
        return switch (this) {
            case X -> new double[] {y, z, x};
            case Y -> new double[] {x, y, z};
            case Z -> new double[] {z, x, y};
        };
    }
}
