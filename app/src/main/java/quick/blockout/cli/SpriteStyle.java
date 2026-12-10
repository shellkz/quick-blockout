package quick.blockout.cli;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import quick.blockout.exporter.AmbientCube;
import quick.blockout.exporter.EdgeOutline;
import quick.blockout.exporter.Framing;
import quick.blockout.exporter.GradientAxis;
import quick.blockout.exporter.SpriteExporter;
import quick.blockout.exporter.ViewAngle;

/** The project's sprite look, shared by the demo models and {@code build sprite}. */
public final class SpriteStyle {

    private SpriteStyle() {
    }

    /** {@code count} views evenly around the model, starting at the front, all at {@code pitch}. */
    public static List<ViewAngle> around(int count, double pitch) {
        if (count < 1) {
            throw new IllegalArgumentException("directions must be at least 1: " + count);
        }
        List<ViewAngle> angles = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            angles.add(new ViewAngle(360.0 * i / count, pitch));
        }
        return angles;
    }

    /** The shared look; only size, angles and edge lines differ per model. */
    public static SpriteExporter create(int size, List<ViewAngle> angles, boolean edges) {
        return create(new Framing.Fit(size), angles, edges);
    }

    /** The shared look at any {@link Framing}: fit to a size, or a fixed pixels per unit. */
    public static SpriteExporter create(Framing framing, List<ViewAngle> angles, boolean edges) {
        Color shadow = new Color(40, 45, 60);
        SpriteExporter sprites = new SpriteExporter(framing, angles)
                .withAmbient(AmbientCube.DEFAULT)  // fill light by facing, relative to the camera
                .withAxisGradient(GradientAxis.Y, shadow, 0.2, 4)  // darker toward the floor
                //.withAxisGradient(GradientAxis.Z, shadow, 0.2, 1)  // a little darker toward the back
                .withDepthShading(shadow, 0.2,  4)
                .withAlphaCutoff(0.5);
        if (edges) {
            sprites = sprites.withEdges(new Color(30, 25, 35), 1, 0.7, EdgeOutline.NONE);  // color, thickness, strength, outline
        }
        return sprites;
    }
}
