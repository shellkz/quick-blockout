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
import quick.blockout.exporter.SpriteSheetExporter;
import quick.blockout.exporter.ViewAngle;
import quick.blockout.json.Json;
import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Solid;

/**
 * {@code build <format> <model.json> [out] [--preview [file.png]] [--ppu <n>]}: reads a model file,
 * builds its mesh and exports it. {@code --ppu} renders sprites at a fixed number of
 * pixels per unit, overriding the file's {@code "size"} or {@code "ppu"}. Without
 * {@code out}, it writes next to the model file: a {@code sprites} folder for sprites,
 * {@code <model name>.obj} for obj. Sprite files are named
 * {@code <model name>_yaw045_pitch030.png}; with {@code --sheet}, all of them go into
 * one sprite sheet, {@code <out>/<model name>_sheet.png}, instead. {@code --preview} also writes a preview
 * image, to the given {@code .png} file or else {@code <model name>_preview.png} next to
 * the output: front, 45 degrees and side views, enlarged to at least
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
    public static final String SHEET_FLAG = "--sheet";

    /** Preview views, left to right: front level, 45 degrees from above, side level. */
    private static final List<ViewAngle> PREVIEW_ANGLES = List.of(
            new ViewAngle(0, 0), new ViewAngle(45, 30), new ViewAngle(90, 0));

    @Override
    public String name() {
        return "build";
    }

    @Override
    public String arguments() {
        return "<sprite|obj|gltf> <model.json> [out] [--preview [file.png]] [--ppu <n>] [--sheet]";
    }

    @Override
    public String summary() {
        return "build a model file (out defaults to sprites/ or <name>.obj next to it)";
    }

    @Override
    public void run(List<String> args, PrintStream out) throws IOException {
        List<String> rest = new ArrayList<>(args);
        Path previewFile = takePreview(rest);
        boolean sheet = rest.remove(SHEET_FLAG);
        boolean preview = previewFile != null;
        Double ppu = takePpu(rest);
        for (String arg : rest) {
            if (arg.startsWith("--")) {
                throw new UsageException("unknown option \"" + arg + "\" (expected " + PREVIEW_FLAG
                        + " [file.png], " + SHEET_FLAG + " or " + PPU_FLAG + " <n>)");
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
        if (sheet && !format.equals("sprite")) {
            throw new UsageException(SHEET_FLAG + " is only for build sprite");
        }
        String name = stem(in.getFileName().toString());
        Path folder = in.toAbsolutePath().getParent();
        Path target = rest.size() == 3 ? Path.of(rest.get(2))
                : folder.resolve(format.equals("obj") ? name + ".obj" : "sprites");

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
            SpriteExporter sprites = SpriteStyle.create(sprite.framing(), sprite.angles(), sprite.edges())
                    .withFilePrefix(name + "_");
            SpriteExporter.Canvas canvas = canvas(sprites, mesh, sprite);
            String where;
            if (sheet) {
                Path sheetFile = target.resolve(name + "_sheet.png");
                new SpriteSheetExporter(sprites).export(mesh, sheetFile);
                out.println("wrote sprite sheet " + sheetFile + ": " + sprite.angles().size()
                        + " frames of " + canvas.width() + " x " + canvas.height() + " in one row, "
                        + "no gaps (" + mesh.triangleCount() + " triangles). Frames, left to right:");
                for (int i = 0; i < sprite.angles().size(); i++) {
                    out.println("  " + i + ": " + sprite.angles().get(i).fileName());
                }
                where = "every frame";
            } else {
                sprites.export(mesh, target);
                out.println("wrote " + sprite.angles().size() + " sprites, " + canvas.width() + " x "
                        + canvas.height() + ", to " + target + " (" + mesh.triangleCount() + " triangles):");
                for (ViewAngle angle : sprite.angles()) {
                    out.println("  " + sprites.fileName(angle));
                }
                where = "every sprite";
            }
            if (sprite.framing() instanceof Framing.PixelsPerUnit) {
                out.printf("anchor (footprint center at the bottom of the model): pixel %s, %s "
                        + "from the top left, the same in %s%n",
                        number(canvas.anchorX()), number(canvas.anchorY()), where);
            }
        }
        if (preview) {
            if (previewFile.equals(DEFAULT_PREVIEW)) {
                previewFile = target.toAbsolutePath().normalize().resolveSibling(name + "_preview.png");
            }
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

    /** Stands for "--preview without a file": the default place next to the output. */
    private static final Path DEFAULT_PREVIEW = Path.of("");

    /**
     * Removes {@code --preview} and its optional file from {@code args}. The next
     * argument is the preview file only if it ends in {@code .png}, so it is never
     * mistaken for the output path. Returns null without {@code --preview},
     * {@link #DEFAULT_PREVIEW} without a file.
     */
    private static Path takePreview(List<String> args) {
        int i = args.indexOf(PREVIEW_FLAG);
        if (i < 0) {
            return null;
        }
        boolean hasFile = i + 1 < args.size() && args.get(i + 1).toLowerCase().endsWith(".png");
        Path file = hasFile ? Path.of(args.get(i + 1)) : DEFAULT_PREVIEW;
        args.subList(i, hasFile ? i + 2 : i + 1).clear();
        return file;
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
