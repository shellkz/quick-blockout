package quick.blockout.exporter;

/**
 * World axis for {@link SpriteExporter#withAxisGradient}. Each axis is measured over
 * the mesh's bounding box, from 0 (no tint) to 1 (full tint).
 */
public enum GradientAxis {

    /** 0 on the center line, 1 at the left and right sides; symmetric, so mirrored views stay mirrored. */
    X,

    /** 0 at the top, 1 at the bottom. */
    Y,

    /** 0 at the front (+z), 1 at the back (-z). */
    Z
}
