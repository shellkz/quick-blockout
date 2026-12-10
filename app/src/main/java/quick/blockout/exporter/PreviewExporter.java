package quick.blockout.exporter;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import quick.blockout.mesh.Mesh;

/**
 * Writes one PNG that shows the model from a few angles side by side, for checking a
 * model at a glance. Each view is enlarged by a whole-number factor with nearest-neighbor
 * scaling, so pixels stay square and sharp, until its longer side is at least
 * {@code minSize}.
 */
public final class PreviewExporter implements Exporter {

    private final SpriteExporter views;
    private final int minSize;

    /**
     * @param views   renders the views, in the order they appear from left to right
     * @param minSize the least length of each view's longer side in the preview
     */
    public PreviewExporter(SpriteExporter views, int minSize) {
        if (minSize < 1) {
            throw new IllegalArgumentException("minSize must be positive: " + minSize);
        }
        this.views = views;
        this.minSize = minSize;
    }

    /** Writes the preview to the file {@code out}. */
    @Override
    public void export(Mesh mesh, Path out) throws IOException {
        List<BufferedImage> images = views.renderAll(mesh);
        // All views share one image size.
        int side = Math.max(images.get(0).getWidth(), images.get(0).getHeight());
        int factor = Math.max(1, (minSize + side - 1) / side);  // ceil(minSize / side)
        int gap = factor;  // one source pixel between views
        int width = -gap;
        int height = 0;
        for (BufferedImage image : images) {
            width += image.getWidth() * factor + gap;
            height = Math.max(height, image.getHeight() * factor);
        }
        BufferedImage sheet = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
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
        Path parent = out.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        SpriteExporter.writePng(sheet, out);
    }
}
