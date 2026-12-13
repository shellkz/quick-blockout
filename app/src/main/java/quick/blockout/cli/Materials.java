package quick.blockout.cli;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The model's materials: named parts an engine can give a material or color of its own,
 * such as "cushion" or "handle". Shapes and paints name one with {@code "material"};
 * each name gets an id, 1 for the first, which goes into the material map
 * ({@link quick.blockout.exporter.SpritePass#MATERIAL}).
 *
 * <p>With a {@code "materials"} array in the file, the ids follow its order and a shape
 * may only name a material listed there. Without one, ids follow the order in which
 * shapes first name each material. Either way there are at most {@value #MAX} of them.
 *
 * <p>A material's color is the one given in the array, else the color of the first
 * shape that names it. Shapes of one material in other colors are allowed but reported
 * by {@link #warnings()}, since an engine gives the whole material one color.
 */
final class Materials {

    static final int MAX = 4;
    static final List<String> FIELDS = List.of("name", "color");

    /** One material; {@code color} is null until it is given or a shape names it. */
    record Material(int id, String name, Color color, boolean colorGiven) {
    }

    private final boolean declared;
    private final List<String> names = new ArrayList<>();
    private final List<Color> colors = new ArrayList<>();
    private final List<Boolean> colorGiven = new ArrayList<>();
    /** Every shape color seen per material, in order, for the warnings. */
    private final List<Set<Color>> shapeColors = new ArrayList<>();

    private Materials(boolean declared) {
        this.declared = declared;
    }

    /** Materials collected from the shapes as they name them. */
    static Materials collected() {
        return new Materials(false);
    }

    /** The file's {@code "materials"} array if it has one, else {@link #collected()}. */
    static Materials of(Fields file) {
        if (!file.has("materials")) {
            return collected();
        }
        String path = file.path("materials");
        List<Object> list = Fields.array(file.get("materials"), path);
        if (list.size() > MAX) {
            throw new InputException(path, "at most " + MAX + " materials, got " + list.size());
        }
        Materials materials = new Materials(true);
        for (int i = 0; i < list.size(); i++) {
            Fields f = new Fields(list.get(i), path + "[" + i + "]", FIELDS);
            String name = name(f.get("name"), f.path("name"));
            if (materials.names.contains(name)) {
                throw new InputException(f.path("name"), "material \"" + name + "\" is listed twice");
            }
            materials.add(name, f.has("color") ? f.color("color", null) : null);
        }
        return materials;
    }

    /**
     * The id of the material a shape at {@code path} names, adding the material if the
     * file does not list materials.
     *
     * @param value      the shape's {@code "material"} value
     * @param shapeColor the shape's color
     */
    int id(Object value, Color shapeColor, String path) {
        String name = name(value, path);
        int index = names.indexOf(name);
        if (index < 0) {
            if (declared) {
                throw new InputException(path, "unknown material \"" + name + "\"; the file's "
                        + "\"materials\" lists " + quoted(names));
            }
            if (names.size() == MAX) {
                throw new InputException(path, "at most " + MAX + " materials; this would be the "
                        + (MAX + 1) + "th after " + quoted(names));
            }
            add(name, null);
            index = names.size() - 1;
        }
        if (colors.get(index) == null) {
            colors.set(index, shapeColor);
        }
        shapeColors.get(index).add(shapeColor);
        return index + 1;
    }

    boolean isEmpty() {
        return names.isEmpty();
    }

    /** In id order. */
    List<Material> list() {
        List<Material> list = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            list.add(new Material(i + 1, names.get(i), colors.get(i), colorGiven.get(i)));
        }
        return list;
    }

    /** Materials whose shapes have more than one color, without a color of their own. */
    List<String> warnings() {
        List<String> warnings = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            if (!colorGiven.get(i) && shapeColors.get(i).size() > 1) {
                List<String> hex = new ArrayList<>();
                for (Color c : shapeColors.get(i)) {
                    hex.add(hex(c));
                }
                warnings.add("material \"" + names.get(i) + "\" has shapes in " + hex.size()
                        + " colors (" + String.join(", ", hex) + "); its color is the first, "
                        + hex(colors.get(i)) + ". Give the shapes one color, or give the material "
                        + "a color in \"materials\".");
            }
        }
        return warnings;
    }

    static String hex(Color color) {
        return String.format("#%06x", color.getRGB() & 0xffffff);
    }

    private void add(String name, Color color) {
        names.add(name);
        colors.add(color);
        colorGiven.add(color != null);
        shapeColors.add(new LinkedHashSet<>());
    }

    private static String name(Object value, String path) {
        if (!(value instanceof String s) || s.isBlank()) {
            throw new InputException(path, "expected a material name (a non-empty string), got "
                    + Fields.describe(value));
        }
        return s;
    }

    private static String quoted(List<String> names) {
        if (names.isEmpty()) {
            return "none";
        }
        List<String> q = new ArrayList<>();
        for (String n : names) {
            q.add("\"" + n + "\"");
        }
        return String.join(", ", q);
    }
}
