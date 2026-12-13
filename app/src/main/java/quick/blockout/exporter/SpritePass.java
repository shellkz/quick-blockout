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
    NORMAL("_normal"),

    /**
     * Material ids, for an engine that gives parts of the sprite materials of its own:
     * red is the id times {@value #MATERIAL_STEP} (0 for none, 51 for id 1 ... 255 for
     * id {@value #MAX_MATERIAL}; decode as round(red / 255 * 5)), the id most of the
     * pixel's samples have. Green is how far the edge line color covers the pixel,
     * 0..255 (the share of its samples on a line times the line strength), so an engine
     * can draw the lines over a new color as mix(color, line color, green). Blue is the
     * depth along the view direction (larger is nearer the camera), from the world point
     * at the anchor, mapped from -range..+range to 0..255 with the range
     * {@link SpriteExporter#depthRange}; with the pixel's position on screen it gives the
     * point's position in the model, for textures laid on in model space.
     * Same coverage as the color passes.
     */
    MATERIAL("_material");

    /** Red value per material id in the {@link #MATERIAL} pass. */
    public static final int MATERIAL_STEP = 51;

    /** The largest material id the {@link #MATERIAL} pass can hold. */
    public static final int MAX_MATERIAL = 255 / MATERIAL_STEP;

    private final String suffix;

    SpritePass(String suffix) {
        this.suffix = suffix;
    }

    /** Put after a file name's stem, such as {@code "_normal"}; empty for color passes. */
    public String suffix() {
        return suffix;
    }
}
