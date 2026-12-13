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
import quick.blockout.exporter.SpritePass;
import quick.blockout.exporter.SpriteSheetExporter;
import quick.blockout.exporter.ViewAngle;
import quick.blockout.json.Json;
import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Solid;

/**
 * {@code build <format> <model.json> [out]} plus the {@link #options()}: reads a model file,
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

    private static final List<String> FILE_FIELDS = List.of("solid", "sprite", "materials");
    private static final List<String> SPRITE_FIELDS =
            List.of("size", "ppu", "pitch", "directions", "angles", "edges", "unlit", "normal", "material_map");

    public static final int DEFAULT_SIZE = 64;
    public static final double DEFAULT_PITCH = 30;
    public static final int DEFAULT_DIRECTIONS = 8;
    public static final int PREVIEW_MIN_SIZE = 256;
    static final Option PREVIEW = Option.optionalPng("--preview", "file.png",
            "also write a preview image: front, 45 degrees and side views side by side, "
            + "enlarged to at least " + PREVIEW_MIN_SIZE + " px each, for a quick look. It goes "
            + "to the given .png file, or else to <model name>_preview.png next to the output. "
            + "Give a file outside the game project, so the engine does not import it.");
    static final Option PPU = Option.value("--ppu", "<n>",
            "render sprites at n pixels per meter (see SPRITE SETTINGS), overriding the file's "
            + "\"size\" or \"ppu\". Use it when a project needs one scale for all models.");
    static final Option SHEET = Option.flag("--sheet",
            "sprite only: write one sprite sheet, <out-dir>/<model name>_sheet.png, instead of "
            + "one PNG per view: the views in one row, left to right in the order of the "
            + "angles (yaw 0, 45, 90, ... by default), all the same size, no gaps. In Godot, "
            + "set the Sprite2D's hframes to the number of views. build lists the frame order.");
    static final Option UNLIT = Option.flag("--unlit",
            "sprite only: color without lighting or shading, edge lines kept: the albedo "
            + "for an engine that lights sprites itself (use with --normal). Same as "
            + "\"unlit\": true in the file.");
    static final Option NORMAL = Option.flag("--normal",
            "sprite only: also write a normal map next to each sprite, <name>_yaw000_pitch030"
            + "_normal.png (with --sheet: <model name>_sheet_normal.png), the same size and "
            + "layout. Godot's convention: red right, green up, blue toward the viewer. In "
            + "Godot, put the sprite and its normal map in one CanvasTexture. With --preview, "
            + "the preview gets a second row with the normal maps. Same as \"normal\": true "
            + "in the file.");

    /** Preview views, left to right: front level, 45 degrees from above, side level. */
    private static final List<ViewAngle> PREVIEW_ANGLES = List.of(
            new ViewAngle(0, 0), new ViewAngle(45, 30), new ViewAngle(90, 0));

    @Override
    public String name() {
        return "build";
    }

    @Override
    public String arguments() {
        return "<sprite|obj|gltf> <model.json> [out]";
    }

    @Override
    public List<Option> options() {
        return List.of(PREVIEW, PPU, SHEET, UNLIT, NORMAL);
    }

    @Override
    public String summary() {
        return "build a model file (out defaults to sprites/ or <name>.obj next to it)";
    }

    @Override
    public void run(List<String> args, PrintStream out) throws IOException {
        Arguments arguments = Arguments.parse(args, options());
        List<String> rest = arguments.positionals();
        boolean preview = arguments.has(PREVIEW);
        boolean sheet = arguments.has(SHEET);
        Double ppu = ppu(arguments);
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
        for (Option spriteOnly : List.of(SHEET, UNLIT, NORMAL)) {
            if (arguments.has(spriteOnly) && !format.equals("sprite")) {
                throw new UsageException(spriteOnly.name() + " is only for build sprite");
            }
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
        Materials materials = Materials.of(file);
        Solid solid = SolidJson.parse(file.get("solid"), "solid", materials);
        for (String warning : materials.warnings()) {
            out.println("warning: " + warning);
        }
        // Read the sprite settings before the slow build, so mistakes show up at once.
        Sprite sprite = format.equals("sprite") || preview
                ? sprite(file, ppu, arguments.has(UNLIT), arguments.has(NORMAL), materials)
                : null;

        Mesh mesh = solid.toMesh();
        if (mesh.isEmpty()) {
            throw new InputException("solid", "the model is empty (did a subtract cut away everything?)");
        }
        if (format.equals("obj")) {
            new ObjExporter().export(mesh, target);
            out.println("wrote " + target + " (" + mesh.triangleCount() + " triangles)");
        } else {
            SpriteExporter sprites = sprite.style(sprite.angles()).withFilePrefix(name + "_");
            SpriteExporter normals = sprites.withPass(SpritePass.NORMAL);
            SpriteExporter materialMaps = sprites.withPass(SpritePass.MATERIAL);
            String materialSheet = name + "_sheet" + SpritePass.MATERIAL.suffix() + ".png";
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
                if (sprite.normal()) {
                    Path normalFile = target.resolve(name + "_sheet" + SpritePass.NORMAL.suffix() + ".png");
                    new SpriteSheetExporter(normals).export(mesh, normalFile);
                    out.println("wrote normal map sheet " + normalFile + ", same size and frames");
                }
                if (sprite.materialMap()) {
                    Path materialFile = target.resolve(materialSheet);
                    new SpriteSheetExporter(materialMaps).export(mesh, materialFile);
                    out.println("wrote material map sheet " + materialFile + ", same size and frames");
                }
                where = "every frame";
            } else {
                sprites.export(mesh, target);
                out.println("wrote " + sprite.angles().size() + " sprites, " + canvas.width() + " x "
                        + canvas.height() + ", to " + target + " (" + mesh.triangleCount() + " triangles):");
                for (ViewAngle angle : sprite.angles()) {
                    out.println("  " + sprites.fileName(angle));
                }
                if (sprite.normal()) {
                    normals.export(mesh, target);
                    out.println("wrote " + sprite.angles().size() + " normal maps, same size, to " + target + ":");
                    for (ViewAngle angle : sprite.angles()) {
                        out.println("  " + normals.fileName(angle));
                    }
                }
                if (sprite.materialMap()) {
                    materialMaps.export(mesh, target);
                    out.println("wrote " + sprite.angles().size() + " material maps, same size, to " + target + ":");
                    for (ViewAngle angle : sprite.angles()) {
                        out.println("  " + materialMaps.fileName(angle));
                    }
                }
                where = "every sprite";
            }
            if (sprite.framing() instanceof Framing.PixelsPerUnit) {
                out.printf("anchor (footprint center at the bottom of the model): pixel %s, %s "
                        + "from the top left, the same in %s%n",
                        number(canvas.anchorX()), number(canvas.anchorY()), where);
            }

            List<SpriteMetadata.Frame> frames = new ArrayList<>();
            for (int i = 0; i < sprite.angles().size(); i++) {
                ViewAngle angle = sprite.angles().get(i);
                frames.add(new SpriteMetadata.Frame(angle,
                        sheet ? null : sprites.fileName(angle),
                        sheet || !sprite.normal() ? null : normals.fileName(angle),
                        sheet || !sprite.materialMap() ? null : materialMaps.fileName(angle),
                        sheet ? i * canvas.width() : 0,
                        sprites.floorAnchor(mesh, angle)));
            }
            printFloorAnchor(frames, canvas, out);
            Path metaFile = target.resolve(SpriteMetadata.fileName(name));
            Files.createDirectories(target);
            Files.writeString(metaFile, SpriteMetadata.json(name, sheet,
                    sprite.framing() instanceof Framing.PixelsPerUnit p ? p.ppu() : null,
                    sheet ? name + "_sheet.png" : null,
                    sheet && sprite.normal() ? name + "_sheet" + SpritePass.NORMAL.suffix() + ".png" : null,
                    sheet && sprite.materialMap() ? materialSheet : null,
                    sprite.unlit(), canvas.width(), canvas.height(),
                    new double[] {canvas.anchorX(), canvas.anchorY()}, frames,
                    sprite.materialMap() ? materials.list() : List.of(), sprites.edgeColor(),
                    sprites.depthRange(mesh)),
                    StandardCharsets.UTF_8);
            out.println("wrote metadata " + metaFile + " (files, frame size and order, anchor, floor point"
                    + (sprite.materialMap() ? ", materials" : "") + ")");
        }
        if (preview) {
            String given = arguments.value(PREVIEW);
            Path previewFile = given.isEmpty()
                    ? target.toAbsolutePath().normalize().resolveSibling(name + "_preview.png")
                    : Path.of(given);
            SpriteExporter views = sprite.style(PREVIEW_ANGLES);
            canvas(views, mesh, sprite);
            List<SpriteExporter> rows = new ArrayList<>(List.of(views));
            List<String> rowNames = new ArrayList<>(List.of("the sprites"));
            if (sprite.normal()) {
                rows.add(views.withPass(SpritePass.NORMAL));
                rowNames.add("the normal maps");
            }
            if (sprite.materialMap()) {
                rows.add(views.withPass(SpritePass.MATERIAL));
                rowNames.add("the material maps");
            }
            new PreviewExporter(rows, PREVIEW_MIN_SIZE).export(mesh, previewFile);
            out.println("wrote preview " + previewFile + " (left to right: front, 45 degrees, side"
                    + (rows.size() > 1 ? "; rows from the top: " + String.join(", ", rowNames) : "") + ")");
        }
    }

    /**
     * Tells the user the floor point when it is not the anchor, as for a mirror hung on a
     * wall: one line if it is the same in every frame, else one per frame.
     */
    private static void printFloorAnchor(List<SpriteMetadata.Frame> frames, SpriteExporter.Canvas canvas,
            PrintStream out) {
        boolean offAnchor = false;
        boolean shared = true;
        double[] first = frames.get(0).floorAnchor();
        for (SpriteMetadata.Frame frame : frames) {
            double[] p = frame.floorAnchor();
            offAnchor |= Math.abs(p[0] - canvas.anchorX()) > 0.5 || Math.abs(p[1] - canvas.anchorY()) > 0.5;
            shared &= Math.abs(p[0] - first[0]) < 0.01 && Math.abs(p[1] - first[1]) < 0.01;
        }
        if (!offAnchor) {
            return;
        }
        String why = "the model does not touch the ground; to place it by its floor position, use this as the pivot";
        if (shared) {
            out.printf("floor point (under the footprint center, at height 0): pixel %s, %s from the top left, "
                    + "the same in every frame (%s)%n", rounded(first[0]), rounded(first[1]), why);
        } else {
            out.println("floor point (under the footprint center, at height 0), per frame (" + why + "):");
            for (SpriteMetadata.Frame frame : frames) {
                out.println("  " + frame.angle().fileName() + ": pixel " + rounded(frame.floorAnchor()[0])
                        + ", " + rounded(frame.floorAnchor()[1]));
            }
        }
    }

    /** To 1/10 pixel, for printing. */
    private static String rounded(double value) {
        return number(Math.round(value * 10) / 10.0);
    }

    /** The value of {@code --ppu}, checked; null if it is not given. */
    private static Double ppu(Arguments arguments) {
        String value = arguments.value(PPU);
        if (value == null) {
            return null;
        }
        double ppu;
        try {
            ppu = Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new UsageException(PPU.name() + " needs a number, got \"" + value + "\"");
        }
        if (!(ppu > 0) || !Double.isFinite(ppu)) {
            throw new UsageException(PPU.name() + " must be positive, got " + value);
        }
        return ppu;
    }

    /** The sprites' size, checked before the slow render; a too-big ppu is reported here. */
    private static SpriteExporter.Canvas canvas(SpriteExporter sprites, Mesh mesh, Sprite sprite) {
        try {
            return sprites.canvas(mesh);
        } catch (IllegalArgumentException e) {
            if (sprite.ppuFromCommandLine()) {
                throw new UsageException(PPU.name() + ": " + e.getMessage());
            }
            throw new InputException("sprite.ppu", e.getMessage());
        }
    }

    /** 12.0 -> "12", 12.5 -> "12.5". */
    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }


    /** The file name without its last extension. */
    private static String stem(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private record Sprite(Framing framing, boolean ppuFromCommandLine, List<ViewAngle> angles,
            boolean edges, boolean unlit, boolean normal, boolean materialMap) {

        /** The project's look with these settings, at {@code angles}; lit or unlit as set. */
        SpriteExporter style(List<ViewAngle> angles) {
            return SpriteStyle.create(framing, angles, edges)
                    .withPass(unlit ? SpritePass.UNLIT : SpritePass.LIT);
        }
    }

    /**
     * @param ppu       {@code --ppu} from the command line, or null
     * @param unlit     {@code --unlit} given; turns it on even if the file says false
     * @param normal    {@code --normal} given; likewise
     * @param materials the model's materials: a material map is written when it has any,
     *                  unless the file says "material_map": false
     */
    private static Sprite sprite(Fields file, Double ppu, boolean unlit, boolean normal,
            Materials materials) {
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
        return new Sprite(framing, ppu != null, angles, edges,
                unlit || f.bool("unlit", false), normal || f.bool("normal", false),
                !materials.isEmpty() && f.bool("material_map", true));
    }
}
