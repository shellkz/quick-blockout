package quick.blockout.exporter;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Lays images side by side in one row, shared by {@link PreviewExporter} and {@link SpriteSheetExporter}. */
final class ImageRow {

    private ImageRow() {
    }

    /**
     * One image with {@code images} from left to right, top-aligned, each enlarged by
     * the whole-number {@code factor} with nearest-neighbor scaling, {@code gap} pixels apart.
     */
    static BufferedImage join(List<BufferedImage> images, int factor, int gap) {
        int width = -gap;
        int height = 0;
        for (BufferedImage image : images) {
            width += image.getWidth() * factor + gap;
            height = Math.max(height, image.getHeight() * factor);
        }
        BufferedImage row = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = row.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            int x = 0;
            for (BufferedImage image : images) {
                g.drawImage(image, x, 0, image.getWidth() * factor, image.getHeight() * factor, null);
                x += image.getWidth() * factor + gap;
            }
        } finally {
            g.dispose();
        }
        return row;
    }

    /** Writes {@code image} as a PNG, creating the file's folder if needed. */
    static void write(BufferedImage image, Path file) throws IOException {
        SpriteExporter.writePng(image, prepare(file));
    }

    /** One image with {@code images} from top to bottom, left-aligned, {@code gap} pixels apart. */
    static BufferedImage stack(List<BufferedImage> images, int gap) {
        if (images.size() == 1) {
            return images.get(0);
        }
        int width = 0;
        int height = -gap;
        for (BufferedImage image : images) {
            width = Math.max(width, image.getWidth());
            height += image.getHeight() + gap;
        }
        BufferedImage column = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = column.createGraphics();
        try {
            int y = 0;
            for (BufferedImage image : images) {
                g.drawImage(image, 0, y, null);
                y += image.getHeight() + gap;
            }
        } finally {
            g.dispose();
        }
        return column;
    }

    /** Creates the folder of {@code file} if needed and returns the file. */
    private static Path prepare(Path file) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        return file;
    }
}
