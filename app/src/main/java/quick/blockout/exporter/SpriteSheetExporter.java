package quick.blockout.exporter;

import java.io.IOException;
import java.nio.file.Path;
import quick.blockout.mesh.Mesh;

/**
 * Writes all sprites of a model as one sprite sheet: a single row of frames, left to
 * right in the order of the views' angles, at their own size and with no gap between
 * them. Every frame has the same size, so frame {@code i} starts at
 * {@code x = i * frameWidth}; in Godot, set the Sprite2D's {@code hframes} to the
 * number of angles and pick a view with {@code frame}. A sheet of another
 * {@link SpritePass} of the same exporter, such as the normal map, has the same layout.
 */
public final class SpriteSheetExporter implements Exporter {

    private final SpriteExporter views;

    /** @param views renders the frames, one per angle */
    public SpriteSheetExporter(SpriteExporter views) {
        this.views = views;
    }

    /** Writes the sheet to the file {@code out}. */
    @Override
    public void export(Mesh mesh, Path out) throws IOException {
        ImageRow.write(ImageRow.join(views.renderAll(mesh), 1, 0), out);
    }
}
