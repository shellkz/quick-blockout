package quick.blockout.cli;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import quick.blockout.exporter.HeightNormalMap;

/**
 * Makes a normal map from a texture, reading brightness as height
 * ({@link HeightNormalMap}): a detail normal map for a part's texture in an engine.
 */
public final class NormalCommand implements Command {

    static final double DEFAULT_STRENGTH = 1;

    static final Option STRENGTH = Option.value("--strength", "<n>",
            "how steep the bumps are, 0 or more (default 1: a black to white step tilts "
            + "about 27 degrees). Pixel art often looks best around 0.3-1.");
    static final Option INVERT = Option.flag("--invert",
            "darker is higher instead of lower, for bright gaps such as mortar between bricks");

    @Override
    public String name() {
        return "normal";
    }

    @Override
    public String arguments() {
        return "<texture.png> [out.png]";
    }

    @Override
    public List<Option> options() {
        return List.of(STRENGTH, INVERT);
    }

    @Override
    public String summary() {
        return "make a normal map (OpenGL style, green up, as Godot uses) from a texture, "
                + "brighter pixels as higher; it tiles like the texture. Default out: "
                + "<texture name>_normal.png next to the texture";
    }

    @Override
    public void run(List<String> args, PrintStream out) throws IOException {
        Arguments arguments = Arguments.parse(args, options());
        List<String> rest = arguments.positionals();
        if (rest.isEmpty() || rest.size() > 2) {
            throw new UsageException("expected a texture and an optional out file, got "
                    + rest.size() + " arguments");
        }
        Path texture = Path.of(rest.get(0));
        Path target = rest.size() == 2 ? Path.of(rest.get(1)) : defaultTarget(texture);
        if (!target.getFileName().toString().toLowerCase().endsWith(".png")) {
            throw new UsageException("the out file must be a .png, got " + target);
        }
        if (target.toAbsolutePath().normalize().equals(texture.toAbsolutePath().normalize())) {
            throw new UsageException("the out file would overwrite the texture: " + target);
        }
        double strength = strength(arguments);

        if (!Files.isRegularFile(texture)) {
            throw new IOException("no such file: " + texture);
        }
        BufferedImage image = ImageIO.read(texture.toFile());
        if (image == null) {
            throw new IOException("not an image this program can read (use PNG or JPEG): " + texture);
        }
        BufferedImage normal = HeightNormalMap.of(image, strength, arguments.has(INVERT));
        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        if (!ImageIO.write(normal, "png", target.toFile())) {
            throw new IOException("no PNG writer available");
        }
        out.println("wrote normal map " + target + " (" + image.getWidth() + " x " + image.getHeight()
                + ", strength " + SpriteMetadata.number(strength)
                + (arguments.has(INVERT) ? ", inverted" : "") + ")");
    }

    /** {@code bricks.png} -> {@code bricks_normal.png} in the same folder. */
    static Path defaultTarget(Path texture) {
        String name = texture.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        return texture.resolveSibling(stem + "_normal.png");
    }

    private static double strength(Arguments arguments) {
        String value = arguments.value(STRENGTH);
        if (value == null) {
            return DEFAULT_STRENGTH;
        }
        double strength;
        try {
            strength = Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new UsageException(STRENGTH.name() + " needs a number, got \"" + value + "\"");
        }
        if (!(strength >= 0) || !Double.isFinite(strength)) {
            throw new UsageException(STRENGTH.name() + " must be 0 or more, got " + value);
        }
        return strength;
    }
}
