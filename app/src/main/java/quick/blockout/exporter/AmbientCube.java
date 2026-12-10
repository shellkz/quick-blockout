package quick.blockout.exporter;

/**
 * Ambient light that depends on which way a surface faces, relative to the camera
 * (an "ambient cube"): one brightness for each of the six directions. A surface's
 * brightness blends the three it leans toward, weighted by the squares of its normal's
 * components, which add up to 1, so the blend is smooth and never brighter than the
 * brightest face.
 *
 * <p>The directions are the camera's, not the world's: {@code front} faces the camera,
 * {@code left} is the left of the picture. So every sprite of a model is lit the same
 * way, whatever angle it is shot from.
 */
public record AmbientCube(double up, double down, double left, double right, double front, double back) {

    /**
     * Brightest from the left, so a side facing left is nearly as bright as a top lit by
     * the main light; then above and the front, darker to the right, darkest from below.
     */
    public static final AmbientCube DEFAULT = new AmbientCube(0.5, 0.15, 0.9, 0.25, 0.4, 0.3);

    /** The same brightness from every side: plain ambient light. */
    public static AmbientCube uniform(double brightness) {
        return new AmbientCube(brightness, brightness, brightness, brightness, brightness, brightness);
    }

    public AmbientCube {
        for (double value : new double[] {up, down, left, right, front, back}) {
            if (!(value >= 0 && Double.isFinite(value))) {
                throw new IllegalArgumentException("brightness must be zero or more and finite: " + value);
            }
        }
    }

    /**
     * Brightness for a unit normal given in camera space.
     *
     * @param r toward the right of the picture
     * @param u toward the top of the picture
     * @param b toward the camera
     */
    double at(double r, double u, double b) {
        return r * r * (r > 0 ? right : left)
                + u * u * (u > 0 ? up : down)
                + b * b * (b > 0 ? front : back);
    }
}
