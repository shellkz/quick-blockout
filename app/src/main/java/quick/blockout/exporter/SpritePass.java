package quick.blockout.exporter;

/**
 * What a {@link SpriteExporter} writes into each pixel. All passes share the camera,
 * image size, anchor and coverage, so their images line up pixel for pixel.
 */
public enum SpritePass {

    /** The usual sprite: vertex colors lit, tinted and with edge lines. */
    LIT(""),

    /**
     * Vertex colors without lighting or tints, edge lines kept: the albedo (diffuse)
     * texture for an engine that lights the sprite with a {@link #NORMAL} map.
     */
    UNLIT(""),

    /**
     * Surface normals in camera space, as Godot expects (OpenGL style): red is +x
     * (screen right), green is +y (screen up), blue is +z (toward the viewer), each
     * mapped from -1..1 to 0..255. A face toward the camera is (128, 128, 255). No
     * edge lines.
     */
    NORMAL("_normal");

    private final String suffix;

    SpritePass(String suffix) {
        this.suffix = suffix;
    }

    /** Put after a file name's stem, such as {@code "_normal"}; empty for color passes. */
    public String suffix() {
        return suffix;
    }
}
