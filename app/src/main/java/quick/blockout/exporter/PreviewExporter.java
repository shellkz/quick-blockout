package quick.blockout.exporter;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import quick.blockout.mesh.Mesh;

/**
 * Writes one PNG that shows the model from a few angles side by side, for checking a
 * model at a glance. Each view is enlarged by a whole-number factor with nearest-neighbor
 * scaling, so pixels stay square and sharp, until its longer side is at least
 * {@code minSize}. With several rows (such as the color views and their normal map),
 * the rows are stacked top to bottom, one enlarged pixel apart.
 */
public final class PreviewExporter implements Exporter {

    private final List<SpriteExporter> rows;
    private final int minSize;

    /**
     * @param views   renders the views, in the order they appear from left to right
     * @param minSize the least length of each view's longer side in the preview
     */
    public PreviewExporter(SpriteExporter views, int minSize) {
        this(List.of(views), minSize);
    }

    /**
     * @param rows    one per row, top to bottom; each renders its views from left to
     *                right. All must make images of the same size, such as one
     *                exporter in different {@link SpritePass passes}
     * @param minSize the least length of each view's longer side in the preview
     */
    public PreviewExporter(List<SpriteExporter> rows, int minSize) {
        if (minSize < 1) {
            throw new IllegalArgumentException("minSize must be positive: " + minSize);
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("at least one row is needed");
        }
        this.rows = List.copyOf(rows);
        this.minSize = minSize;
    }

    /** Writes the preview to the file {@code out}. */
    @Override
    public void export(Mesh mesh, Path out) throws IOException {
        List<BufferedImage> joined = new ArrayList<>();
        int factor = 0;
        for (SpriteExporter views : rows) {
            List<BufferedImage> images = views.renderAll(mesh);
            if (factor == 0) {
                // All views share one image size.
                int side = Math.max(images.get(0).getWidth(), images.get(0).getHeight());
                factor = Math.max(1, (minSize + side - 1) / side);  // ceil(minSize / side)
            }
            // One source pixel between views.
            joined.add(ImageRow.join(images, factor, factor));
        }
        ImageRow.write(ImageRow.stack(joined, factor), out);
    }
}
