package quick.blockout.exporter;

import java.awt.image.BufferedImage;

/**
 * Turns a texture into a normal map for 2D lights, reading its brightness as height
 * (brighter is higher, or lower with {@code invert}). Made for small, tiling pixel-art
 * textures: each pixel's slope comes from its four direct neighbors, with no blur, and
 * the neighbors wrap around the edges, so the normal map tiles like the texture.
 *
 * <p>The output is OpenGL style, as Godot expects: red is +x (right), green is +y (up
 * the image), blue is +z (out of the surface), each mapped from -1..1 to 0..255. A flat
 * pixel is (128, 128, 255). Alpha is copied from the texture.
 */
public final class HeightNormalMap {

    private HeightNormalMap() {
    }

    /**
     * @param texture  the texture to read heights from
     * @param strength how steep a given change in brightness makes the slope: with 1, a
     *                 step from black to white between the two neighbors tilts the
     *                 normal by about 27 degrees; 0 gives a flat map
     * @param invert   true when darker means higher, such as bright mortar between bricks
     */
    public static BufferedImage of(BufferedImage texture, double strength, boolean invert) {
        if (!(strength >= 0) || !Double.isFinite(strength)) {
            throw new IllegalArgumentException("strength must be 0 or more, got " + strength);
        }
        int width = texture.getWidth();
        int height = texture.getHeight();
        double[] heights = new double[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double h = luminance(texture.getRGB(x, y));
                heights[y * width + x] = invert ? 1 - h : h;
            }
        }
        BufferedImage normal = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                // Height change per pixel, rightward and up the image (image y points down).
                double dx = (at(heights, width, height, x + 1, y) - at(heights, width, height, x - 1, y)) / 2;
                double dy = (at(heights, width, height, x, y - 1) - at(heights, width, height, x, y + 1)) / 2;
                double nx = -dx * strength;
                double ny = -dy * strength;
                double nz = 1;
                double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
                int alpha = texture.getRGB(x, y) >>> 24;
                normal.setRGB(x, y, alpha << 24 | channel(nx / length) << 16
                        | channel(ny / length) << 8 | channel(nz / length));
            }
        }
        return normal;
    }

    /** The height at (x, y), wrapping around the edges. */
    private static double at(double[] heights, int width, int height, int x, int y) {
        return heights[Math.floorMod(y, height) * width + Math.floorMod(x, width)];
    }

    /** Perceived brightness, 0..1. */
    private static double luminance(int argb) {
        int r = argb >> 16 & 255;
        int g = argb >> 8 & 255;
        int b = argb & 255;
        return (0.299 * r + 0.587 * g + 0.114 * b) / 255;
    }

    /** -1..1 to 0..255; 0 maps to 128, as normal maps expect. */
    private static int channel(double value) {
        return (int) Math.max(0, Math.min(255, Math.floor((value * 0.5 + 0.5) * 255 + 0.5)));
    }
}
