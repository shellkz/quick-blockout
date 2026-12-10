package quick.blockout.exporter;

/**
 * How {@link SpriteExporter} sizes the image and scales the model into it.
 *
 * <ul>
 *   <li>{@link Fit}: a fixed square image; each model is scaled to fill it, so the scale
 *       differs between models.
 *   <li>{@link PixelsPerUnit}: a fixed scale, the same for every model; the image size
 *       follows from the model's size, so small things come out small.
 * </ul>
 */
public sealed interface Framing {

    /**
     * A {@code size} x {@code size} image. The view is framed on the model's bounding
     * sphere, which looks the same from every direction, so a model has the same scale
     * in all its sprites.
     */
    record Fit(int size) implements Framing {
        public Fit {
            if (size <= 0) {
                throw new IllegalArgumentException("size must be positive: " + size);
            }
        }
    }

    /**
     * {@code ppu} pixels per world unit (meter). All views of a model share one image
     * size, just big enough for the model from every view, plus {@value #PADDING} pixels
     * on each side; the width is rounded up to an even number. The anchor, the center of
     * the model's footprint at its lowest point, lands on the same pixel corner in every
     * view, at the horizontal middle of the image.
     */
    record PixelsPerUnit(double ppu) implements Framing {

        /** Empty pixels around the model, for edge lines and anti-aliasing. */
        public static final int PADDING = 2;

        /** Largest width or height allowed, to catch a scale that is far too big. */
        public static final int MAX_SIZE = 4096;

        public PixelsPerUnit {
            if (!(ppu > 0) || !Double.isFinite(ppu)) {
                throw new IllegalArgumentException("ppu must be positive and finite: " + ppu);
            }
        }
    }
}
