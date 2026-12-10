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
import quick.blockout.exporter.Framing;
import quick.blockout.exporter.ObjExporter;
import quick.blockout.exporter.PreviewExporter;
import quick.blockout.exporter.SpriteExporter;
import quick.blockout.exporter.ViewAngle;
import quick.blockout.json.Json;
import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Solid;

/**
 * {@code build <format> <model.json> [out] [--preview] [--ppu <n>]}: reads a model file,
 * builds its mesh and exports it. {@code --ppu} renders sprites at a fixed number of
 * pixels per unit, overriding the file's {@code "size"} or {@code "ppu"}. Without {@code out}, it writes to {@code ./<model name>} (a folder
 * for sprites, {@code .obj} for obj). {@code --preview} also writes
 * {@code <out>_preview.png}: front, 45 degrees and side views, enlarged to at least
 * {@value #PREVIEW_MIN_SIZE} pixels each. The file holds {@code "solid"} (the solid tree, see {@link SolidJson}) and,
 * for sprites, an optional {@code "sprite"} object with the render settings.
 */
public final class BuildCommand implements Command {

    private static final List<String> FILE_FIELDS = List.of("solid", "sprite");
    private static final List<String> SPRITE_FIELDS =
            List.of("size", "ppu", "pitch", "directions", "angles", "edges");

    public static final int DEFAULT_SIZE = 64;
    public static final double DEFAULT_PITCH = 30;
    public static final int DEFAULT_DIRECTIONS = 8;
    public static final int PREVIEW_MIN_SIZE = 256;
    public static final String PREVIEW_FLAG = "--preview";
    public static final String PPU_FLAG = "--ppu";

    /** Preview views, left to right: front level, 45 degrees from above, side level. */
    private static final List<ViewAngle> PREVIEW_ANGLES = List.of(
            new ViewAngle(0, 0), new ViewAngle(45, 30), new ViewAngle(90, 0));

    @Override
    public String name() {
        return "build";
    }

    @Override
    public String arguments() {
        return "<sprite|obj|gltf> <model.json> [out] [--preview] [--ppu <n>]";
    }

    @Override
    public String summary() {
        return "build a model file (out defaults to ./<model name>)";
    }

    @Override
    public void run(List<String> args, PrintStream out) throws IOException {
        List<String> rest = new ArrayList<>(args);
        boolean preview = rest.remove(PREVIEW_FLAG);
        Double ppu = takePpu(rest);
        for (String arg : rest) {
            if (arg.startsWith("--")) {
                throw new UsageException("unknown option \"" + arg + "\" (expected " + PREVIEW_FLAG
                        + " or " + PPU_FLAG + " <n>)");
            }
        }
        if (rest.size() < 2 || rest.size() > 3) {
            throw new UsageException("expected 2 or 3 arguments, got " + rest.size());
        }
        String format = rest.get(0);
        Path in = Path.of(rest.get(1));
        if (!format.equals("sprite") && !format.equals("obj")) {
            if (format.equals("gltf")) {
                throw new UsageException("gltf is not available yet; use sprite or obj");
            }
            throw new UsageException("unknown format \"" + format + "\" (expected sprite or obj)");
        }
        String name = stem(in.getFileName().toString());
        Path target = rest.size() == 3 ? Path.of(rest.get(2))
                : Path.of(format.equals("obj") ? name + ".obj" : name);

        String text;
        try {
            text = Files.readString(in, StandardCharsets.UTF_8);
        } catch (NoSuchFileException e) {
            throw new UsageException("model file not found: " + in);
        }
        Fields file = new Fields(Json.parse(text), "(file)", FILE_FIELDS);
        Solid solid = SolidJson.parse(file.get("solid"), "solid");
        // Read the sprite settings before the slow build, so mistakes show up at once.
        Sprite sprite = format.equals("sprite") || preview ? sprite(file, ppu) : null;

        Mesh mesh = solid.toMesh();
        if (mesh.isEmpty()) {
            throw new InputException("solid", "the model is empty (did a subtract cut away everything?)");
        }
        if (format.equals("obj")) {
            new ObjExporter().export(mesh, target);
            out.println("wrote " + target + " (" + mesh.triangleCount() + " triangles)");
        } else {
            SpriteExporter sprites = SpriteStyle.create(sprite.framing(), sprite.angles(), sprite.edges());
            SpriteExporter.Canvas canvas = canvas(sprites, mesh, sprite);
            sprites.export(mesh, target);
            out.println("wrote " + sprite.angles().size() + " sprites, " + canvas.width() + " x "
                    + canvas.height() + ", to " + target + " (" + mesh.triangleCount() + " triangles):");
            for (ViewAngle angle : sprite.angles()) {
                out.println("  " + angle.fileName() + ".png");
            }
            if (sprite.framing() instanceof Framing.PixelsPerUnit) {
                out.printf("anchor (footprint center at the bottom of the model): pixel %s, %s "
                        + "from the top left, the same in every sprite%n",
                        number(canvas.anchorX()), number(canvas.anchorY()));
            }
        }
        if (preview) {
            Path previewFile = previewPath(target);
            SpriteExporter views = SpriteStyle.create(sprite.framing(), PREVIEW_ANGLES, sprite.edges());
            canvas(views, mesh, sprite);
            new PreviewExporter(views, PREVIEW_MIN_SIZE).export(mesh, previewFile);
            out.println("wrote preview " + previewFile + " (left to right: front, 45 degrees, side)");
        }
    }

    /** Removes {@code --ppu <n>} from {@code args}; returns n, or null if it is not there. */
    private static Double takePpu(List<String> args) {
        int i = args.indexOf(PPU_FLAG);
        if (i < 0) {
            return null;
        }
        if (i + 1 >= args.size()) {
            throw new UsageException(PPU_FLAG + " needs a number, such as " + PPU_FLAG + " 48");
        }
        String value = args.get(i + 1);
        double ppu;
        try {
            ppu = Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new UsageException(PPU_FLAG + " needs a number, got \"" + value + "\"");
        }
        if (!(ppu > 0) || !Double.isFinite(ppu)) {
            throw new UsageException(PPU_FLAG + " must be positive, got " + value);
        }
        args.subList(i, i + 2).clear();
        return ppu;
    }

    /** The sprites' size, checked before the slow render; a too-big ppu is reported here. */
    private static SpriteExporter.Canvas canvas(SpriteExporter sprites, Mesh mesh, Sprite sprite) {
        try {
            return sprites.canvas(mesh);
        } catch (IllegalArgumentException e) {
            if (sprite.ppuFromCommandLine()) {
                throw new UsageException(PPU_FLAG + ": " + e.getMessage());
            }
            throw new InputException("sprite.ppu", e.getMessage());
        }
    }

    /** 12.0 -> "12", 12.5 -> "12.5". */
    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    /** {@code signpost} -> {@code signpost_preview.png}, {@code car.obj} -> {@code car_preview.png}. */
    private static Path previewPath(Path target) {
        Path full = target.toAbsolutePath().normalize();
        String base = full.getFileName() == null ? "model" : stem(full.getFileName().toString());
        return full.resolveSibling(base + "_preview.png");
    }

    /** The file name without its last extension. */
    private static String stem(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private record Sprite(Framing framing, boolean ppuFromCommandLine, List<ViewAngle> angles,
            boolean edges) {
    }

    /** @param ppu {@code --ppu} from the command line, or null */
    private static Sprite sprite(Fields file, Double ppu) {
        Fields f = new Fields(file.has("sprite") ? file.get("sprite") : Map.of(), "sprite",
                SPRITE_FIELDS);
        if (f.has("size") && f.has("ppu")) {
            throw new InputException(f.path(), "give either \"size\" (fit the model to the image) "
                    + "or \"ppu\" (pixels per unit), not both");
        }
        Framing framing;
        if (ppu != null) {
            framing = new Framing.PixelsPerUnit(ppu);
        } else if (f.has("ppu")) {
            double fromFile = f.number("ppu", 0);
            if (!(fromFile > 0) || !Double.isFinite(fromFile)) {
                throw new InputException(f.path("ppu"), "must be positive, got " + fromFile);
            }
            framing = new Framing.PixelsPerUnit(fromFile);
        } else {
            int size = f.integer("size", DEFAULT_SIZE);
            if (size < 1 || size > 4096) {
                throw new InputException(f.path("size"), "must be 1..4096, got " + size);
            }
            framing = new Framing.Fit(size);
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
        return new Sprite(framing, ppu != null, angles, edges);
    }
}
