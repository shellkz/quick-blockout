package quick.blockout.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import quick.blockout.builder.JcsgMeshBuilder;
import quick.blockout.builder.MeshBuilder;
import quick.blockout.exporter.ObjExporter;
import quick.blockout.exporter.ViewAngle;
import quick.blockout.json.Json;
import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Solid;

/**
 * {@code build <format> <model.json> <out>}: reads a model file, builds its mesh and
 * exports it. The file holds {@code "solid"} (the solid tree, see {@link SolidJson}) and,
 * for sprites, an optional {@code "sprite"} object with the render settings.
 */
public final class BuildCommand implements Command {

    private static final List<String> FILE_FIELDS = List.of("solid", "sprite");
    private static final List<String> SPRITE_FIELDS =
            List.of("size", "pitch", "directions", "angles", "edges");

    public static final int DEFAULT_SIZE = 64;
    public static final double DEFAULT_PITCH = 30;
    public static final int DEFAULT_DIRECTIONS = 8;

    private final MeshBuilder builder = new JcsgMeshBuilder();

    @Override
    public String name() {
        return "build";
    }

    @Override
    public String arguments() {
        return "<sprite|obj|gltf> <model.json> <out>";
    }

    @Override
    public String summary() {
        return "build a model file; out is a folder for sprite, a file for obj";
    }

    @Override
    public void run(List<String> args, PrintStream out) throws IOException {
        if (args.size() != 3) {
            throw new UsageException("expected 3 arguments, got " + args.size());
        }
        String format = args.get(0);
        Path in = Path.of(args.get(1));
        Path target = Path.of(args.get(2));
        if (!format.equals("sprite") && !format.equals("obj")) {
            if (format.equals("gltf")) {
                throw new UsageException("gltf is not available yet; use sprite or obj");
            }
            throw new UsageException("unknown format \"" + format + "\" (expected sprite or obj)");
        }

        String text;
        try {
            text = Files.readString(in, StandardCharsets.UTF_8);
        } catch (NoSuchFileException e) {
            throw new UsageException("model file not found: " + in);
        }
        Fields file = new Fields(Json.parse(text), "(file)", FILE_FIELDS);
        Solid solid = SolidJson.parse(file.get("solid"), "solid");
        // Read the sprite settings before the slow build, so mistakes show up at once.
        Sprite sprite = format.equals("sprite") ? sprite(file) : null;

        Mesh mesh = builder.build(solid);
        if (mesh.isEmpty()) {
            throw new InputException("solid", "the model is empty (did a subtract cut away everything?)");
        }
        if (sprite == null) {
            new ObjExporter().export(mesh, target);
            out.println("wrote " + target + " (" + mesh.triangleCount() + " triangles)");
        } else {
            SpriteStyle.create(sprite.size(), sprite.angles(), sprite.edges()).export(mesh, target);
            out.println("wrote " + sprite.angles().size() + " sprites, " + sprite.size() + " x "
                    + sprite.size() + ", to " + target + " (" + mesh.triangleCount() + " triangles):");
            for (ViewAngle angle : sprite.angles()) {
                out.println("  " + angle.fileName() + ".png");
            }
        }
    }

    private record Sprite(int size, List<ViewAngle> angles, boolean edges) {
    }

    private static Sprite sprite(Fields file) {
        Fields f = new Fields(file.has("sprite") ? file.get("sprite") : Map.of(), "sprite",
                SPRITE_FIELDS);
        int size = f.integer("size", DEFAULT_SIZE);
        if (size < 1 || size > 4096) {
            throw new InputException(f.path("size"), "must be 1..4096, got " + size);
        }
        boolean edges = f.bool("edges", true);

        List<ViewAngle> angles;
        try {
            if (f.has("angles")) {
                if (f.has("pitch") || f.has("directions")) {
                    throw new InputException(f.path(), "give either \"angles\" or "
                            + "\"pitch\" / \"directions\", not both");
                }
                List<Object> list = Fields.array(f.get("angles"), f.path("angles"));
                if (list.isEmpty()) {
                    throw new InputException(f.path("angles"), "needs at least one [yaw, pitch]");
                }
                angles = new ArrayList<>();
                for (int i = 0; i < list.size(); i++) {
                    String p = f.path("angles") + "[" + i + "]";
                    double[] yp = Fields.numbers(list.get(i), p, 2);
                    try {
                        angles.add(new ViewAngle(yp[0], yp[1]));
                    } catch (IllegalArgumentException e) {
                        throw new InputException(p, e.getMessage());
                    }
                }
            } else {
                angles = SpriteStyle.around(f.integer("directions", DEFAULT_DIRECTIONS),
                        f.number("pitch", DEFAULT_PITCH));
            }
        } catch (IllegalArgumentException e) {
            // From SpriteStyle.around or ViewAngle: bad directions or pitch.
            throw new InputException(f.path(), e.getMessage());
        }
        return new Sprite(size, angles, edges);
    }
}
