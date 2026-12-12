package quick.blockout.cli;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import quick.blockout.exporter.ViewAngle;

/**
 * The {@code <model name>_meta.json} that {@code build sprite} writes next to its images,
 * so a game engine script can set up the sprites without reading the model file or the
 * build output: image files, frame size and order, anchor and floor point.
 *
 * <p>All pixel positions are from the top left corner of a frame (not of the sheet), in
 * the units {@link quick.blockout.exporter.SpriteExporter.Canvas} uses: 16 is the
 * boundary between pixel columns 15 and 16.
 */
final class SpriteMetadata {

    /** The file name, without folder, for model {@code name}. */
    static String fileName(String name) {
        return name + "_meta.json";
    }

    /**
     * One view: its angle, its images (file names, or null), where it sits in the sheet,
     * and its floor point.
     *
     * @param albedo the color image, or null in a sheet (the sheet's own file is used)
     * @param normal the normal map, or null in a sheet or without normal maps
     * @param x      left edge in the sheet; 0 for separate files
     */
    record Frame(ViewAngle angle, String albedo, String normal, int x, double[] floorAnchor) {
    }

    /**
     * @param model      model name
     * @param sheet      true for one sheet, false for one file per view
     * @param ppu        pixels per meter, or null when the model is fit to a size
     * @param albedo     the sheet's color image, or null for separate files
     * @param normal     the sheet's normal map, or null
     * @param unlit      whether the color images are unlit
     * @param width      frame width in pixels
     * @param height     frame height in pixels
     * @param anchor     the anchor, the same in every frame
     * @param frames     in sheet order, left to right
     */
    static String json(String model, boolean sheet, Double ppu, String albedo, String normal,
            boolean unlit, int width, int height, double[] anchor, List<Frame> frames) {
        double[] sharedFloor = frames.get(0).floorAnchor();
        for (Frame frame : frames) {
            if (!Arrays.equals(rounded(frame.floorAnchor()), rounded(sharedFloor))) {
                sharedFloor = null;  // differs with the pitch
                break;
            }
        }
        List<String> fields = new ArrayList<>();
        fields.add(field("model", string(model)));
        fields.add(field("layout", string(sheet ? "sheet" : "files")));
        fields.add(field("ppu", ppu == null ? "null" : number(ppu)));
        fields.add(field("unlit", String.valueOf(unlit)));
        if (sheet) {
            fields.add(field("albedo", string(albedo)));
            fields.add(field("normal", normal == null ? "null" : string(normal)));
            fields.add(field("hframes", String.valueOf(frames.size())));
        }
        fields.add(field("frame_size", "[" + width + ", " + height + "]"));
        fields.add(field("anchor", point(anchor)));
        fields.add(field("floor_anchor", sharedFloor == null ? "null" : point(sharedFloor)));

        List<String> items = new ArrayList<>();
        for (int i = 0; i < frames.size(); i++) {
            Frame frame = frames.get(i);
            List<String> f = new ArrayList<>();
            f.add(field("index", String.valueOf(i)));
            f.add(field("name", string(frame.angle().fileName())));
            f.add(field("yaw", number(frame.angle().yaw())));
            f.add(field("pitch", number(frame.angle().pitch())));
            if (sheet) {
                f.add(field("x", String.valueOf(frame.x())));
            } else {
                f.add(field("albedo", string(frame.albedo())));
                f.add(field("normal", frame.normal() == null ? "null" : string(frame.normal())));
            }
            f.add(field("floor_anchor", point(frame.floorAnchor())));
            items.add("    {" + String.join(", ", f) + "}");
        }
        fields.add(field("frames", "[\n" + String.join(",\n", items) + "\n  ]"));
        return "{\n  " + String.join(",\n  ", fields) + "\n}\n";
    }

    private static String field(String key, String value) {
        return string(key) + ": " + value;
    }

    private static String point(double[] p) {
        double[] r = rounded(p);
        return "[" + number(r[0]) + ", " + number(r[1]) + "]";
    }

    /** To 1/100 pixel: enough for a pivot, and stable to compare. */
    private static double[] rounded(double[] p) {
        return new double[] {Math.round(p[0] * 100) / 100.0, Math.round(p[1] * 100) / 100.0};
    }

    /** 12.0 -> "12", 12.5 -> "12.5". */
    static String number(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1e15
                ? String.valueOf((long) value) : String.valueOf(value);
    }

    private static String string(String s) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }
}
