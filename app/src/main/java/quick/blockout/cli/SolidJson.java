package quick.blockout.cli;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import quick.blockout.solid.Box;
import quick.blockout.solid.Cylinder;
import quick.blockout.solid.Frustum;
import quick.blockout.solid.Group;
import quick.blockout.solid.Mirror;
import quick.blockout.solid.Paint;
import quick.blockout.solid.Primitive;
import quick.blockout.solid.Solid;
import quick.blockout.solid.Sphere;

/**
 * Turns the JSON form of a solid tree into a {@link Solid}. Each node is an object with
 * exactly one key, the node type:
 *
 * <pre>
 * {"box": {...}}  {"cylinder": {...}}  {"frustum": {...}}  {"sphere": {...}}
 * {"union": [node, ...]}  {"subtract": [node, cutter, ...]}
 * {"paint": {"body": node, "region": node, "color": ...}}
 * {"group": {"nodes": [node, ...], "at": ..., "rotate": ...}}
 * {"mirror": {"axes": ["x", ...], "nodes": [node, ...]}}
 * </pre>
 *
 * Shapes also take "at" (center), "rotate" (degrees about X, Y, Z) and "color"; a box or
 * cylinder can instead be placed by "from" and "to", its two end points. Shapes and
 * paints can name a "material": a part an engine can give a material of its own (see
 * {@link Materials}). Value checks are left to the shapes' constructors; their messages
 * are passed on with the node's path in front.
 */
public final class SolidJson {

    public static final int DEFAULT_CYLINDER_SEGMENTS = 12;

    private static final List<String> TYPES =
            List.of("box", "cylinder", "frustum", "sphere", "union", "subtract", "paint", "group", "mirror");

    private static final List<String> BOX = List.of("size", "from", "to", "at", "rotate", "color", "material");
    private static final List<String> CYLINDER = List.of("radius", "bottomRadius", "topRadius",
            "height", "segments", "from", "to", "at", "rotate", "color", "material");
    private static final List<String> FRUSTUM = List.of("bottom", "top", "height", "topOffset",
            "at", "rotate", "color", "material");
    private static final List<String> MIRROR = List.of("axes", "nodes");
    private static final List<String> GROUP = List.of("nodes", "at", "rotate");
    private static final List<String> PAINT = List.of("body", "region", "color", "material");
    private static final List<String> SPHERE = List.of("radius", "segments", "rings", "at", "rotate",
            "color", "material");

    private final Materials materials;

    private SolidJson(Materials materials) {
        this.materials = materials;
    }

    /**
     * Reads the node {@code value}, found at {@code path} in the file. Materials are
     * collected as shapes name them.
     */
    public static Solid parse(Object value, String path) {
        return parse(value, path, Materials.collected());
    }

    /** Reads the node {@code value}; the material names shapes give are looked up in {@code materials}. */
    static Solid parse(Object value, String path, Materials materials) {
        return new SolidJson(materials).node(value, path);
    }

    private Solid node(Object value, String path) {
        Map<String, Object> node = Fields.object(value, path);
        if (node.size() != 1) {
            throw new InputException(path, "a node must have exactly one key, one of "
                    + String.join(", ", TYPES) + "; got " + node.keySet());
        }
        String type = node.keySet().iterator().next();
        Object body = node.get(type);
        String bodyPath = path + "." + type;
        return switch (type) {
            case "union" -> union(body, bodyPath);
            case "subtract" -> subtract(body, bodyPath);
            case "paint" -> paint(new Fields(body, bodyPath, PAINT));
            case "group" -> group(new Fields(body, bodyPath, GROUP));
            case "mirror" -> mirror(new Fields(body, bodyPath, MIRROR));
            case "box" -> box(new Fields(body, bodyPath, BOX));
            case "cylinder" -> cylinder(new Fields(body, bodyPath, CYLINDER));
            case "frustum" -> frustum(new Fields(body, bodyPath, FRUSTUM));
            case "sphere" -> sphere(new Fields(body, bodyPath, SPHERE));
            default -> throw new InputException(path, "unknown node \"" + type + "\" (expected one of "
                    + String.join(", ", TYPES) + ")");
        };
    }

    /** All children joined, folded left. */
    private Solid union(Object body, String path) {
        List<Object> children = Fields.array(body, path);
        if (children.isEmpty()) {
            throw new InputException(path, "union needs at least one node");
        }
        Solid result = node(children.get(0), path + "[0]");
        for (int i = 1; i < children.size(); i++) {
            result = result.union(node(children.get(i), path + "[" + i + "]"));
        }
        return result;
    }

    /** The first child minus every other one. */
    private Solid subtract(Object body, String path) {
        List<Object> children = Fields.array(body, path);
        if (children.size() < 2) {
            throw new InputException(path, "subtract needs a node and at least one cutter");
        }
        Solid result = node(children.get(0), path + "[0]");
        for (int i = 1; i < children.size(); i++) {
            result = result.subtract(node(children.get(i), path + "[" + i + "]"));
        }
        return result;
    }

    /** The nodes joined, plus their mirror images across each axis. */
    private Solid mirror(Fields f) {
        List<Object> names = Fields.array(f.get("axes"), f.path("axes"));
        if (names.isEmpty()) {
            throw new InputException(f.path("axes"), "give at least one axis: \"x\", \"y\" or \"z\"");
        }
        List<Mirror.Axis> axes = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            String path = f.path("axes") + "[" + i + "]";
            Mirror.Axis axis = switch (names.get(i) instanceof String n ? n.toLowerCase(Locale.ROOT) : "") {
                case "x" -> Mirror.Axis.X;
                case "y" -> Mirror.Axis.Y;
                case "z" -> Mirror.Axis.Z;
                default -> throw new InputException(path, "expected \"x\", \"y\" or \"z\", got "
                        + Fields.describe(names.get(i)));
            };
            if (axes.contains(axis)) {
                throw new InputException(path, "axis " + Fields.describe(names.get(i)) + " is given twice");
            }
            axes.add(axis);
        }
        return new Mirror(children(f), axes);
    }

    /** The "nodes" of a group or mirror, at least one. */
    private List<Solid> children(Fields f) {
        List<Object> nodes = Fields.array(f.get("nodes"), f.path("nodes"));
        if (nodes.isEmpty()) {
            throw new InputException(f.path("nodes"), "give at least one node");
        }
        List<Solid> children = new ArrayList<>(nodes.size());
        for (int i = 0; i < nodes.size(); i++) {
            children.add(node(nodes.get(i), f.path("nodes") + "[" + i + "]"));
        }
        return children;
    }

    /** The nodes joined, then turned by "rotate" about the group's origin and moved to "at". */
    private Solid group(Fields f) {
        List<Solid> children = children(f);
        double[] at = f.numbers("at", 0, 0, 0);
        double[] rotate = f.numbers("rotate", 0, 0, 0);
        return new Group(children).setRotation(rotate[0], rotate[1], rotate[2])
                .setPosition(at[0], at[1], at[2]);
    }

    /** The body with the part inside the region recolored. */
    private Solid paint(Fields f) {
        if (!f.has("color")) {
            throw new InputException(f.path(), "missing field \"color\"");
        }
        Solid body = node(f.get("body"), f.path("body"));
        Solid region = node(f.get("region"), f.path("region"));
        Color color = f.color("color", Primitive.DEFAULT_COLOR);
        Integer material = f.has("material")
                ? materials.id(f.get("material"), color, f.path("material")) : null;
        return new Paint(body, region, color, material);
    }

    private Solid box(Fields f) {
        if (fromTo(f)) {
            if (f.get("size") instanceof List<?> list && list.size() == 3) {
                throw new InputException(f.path("size"), "with \"from\" and \"to\", size is "
                        + "[width, thickness]: the length comes from the two points");
            }
            double[] size = f.numbers("size", 2);
            double[] from = f.numbers("from", 3);
            double[] to = f.numbers("to", 3);
            return color(f, made(f, () -> Box.between(from, to, size[0], size[1])));
        }
        double[] size = f.numbers("size", 3);
        return place(f, () -> new Box(size[0], size[1], size[2]));
    }

    private Solid cylinder(Fields f) {
        double bottom;
        double top;
        if (f.has("radius")) {
            if (f.has("bottomRadius") || f.has("topRadius")) {
                throw new InputException(f.path(), "give either \"radius\" or "
                        + "\"bottomRadius\" and \"topRadius\", not both");
            }
            bottom = f.number("radius");
            top = bottom;
        } else if (f.has("bottomRadius") || f.has("topRadius")) {
            bottom = f.number("bottomRadius");
            top = f.number("topRadius");
        } else {
            throw new InputException(f.path(), "missing field \"radius\" (or \"bottomRadius\" "
                    + "and \"topRadius\")");
        }
        int segments = f.integer("segments", DEFAULT_CYLINDER_SEGMENTS);
        if (fromTo(f)) {
            double[] from = f.numbers("from", 3);
            double[] to = f.numbers("to", 3);
            return color(f, made(f, () -> Cylinder.between(from, to, bottom, top, segments)));
        }
        double height = f.number("height");
        return place(f, () -> new Cylinder(bottom, top, height, segments));
    }

    private Solid frustum(Fields f) {
        double[] bottom = f.numbers("bottom", 2);
        double[] top = f.numbers("top", 2);
        double height = f.number("height");
        double[] offset = f.numbers("topOffset", 0, 0);
        return place(f, () -> new Frustum(bottom[0], bottom[1], top[0], top[1], height)
                .setTopOffset(offset[0], offset[1]));
    }

    private Solid sphere(Fields f) {
        double radius = f.number("radius");
        int segments = f.integer("segments", Sphere.DEFAULT_SEGMENTS);
        int rings = f.integer("rings", f.has("segments")
                ? Math.max(2, segments / 2) : Sphere.DEFAULT_RINGS);
        return place(f, () -> new Sphere(radius, segments, rings));
    }

    /**
     * Whether this shape is placed by "from" and "to" (both needed), which take the place
     * of "at", "rotate" and the length ("height", or a box's y size).
     */
    private static boolean fromTo(Fields f) {
        if (!f.has("from") && !f.has("to")) {
            return false;
        }
        if (!f.has("from") || !f.has("to")) {
            throw new InputException(f.path(), "give both \"from\" and \"to\"");
        }
        for (String key : List.of("at", "rotate", "height")) {
            if (f.has(key)) {
                throw new InputException(f.path(key), "\"from\" and \"to\" already place the shape: "
                        + "leave out \"" + key + "\"");
            }
        }
        return true;
    }

    /** Makes the shape, then turns it by "rotate", moves it to "at" and colors it. */
    private Solid place(Fields f, Supplier<Primitive> shape) {
        double[] at = f.numbers("at", 0, 0, 0);
        double[] rotate = f.numbers("rotate", 0, 0, 0);
        return color(f, made(f, shape).setRotation(rotate[0], rotate[1], rotate[2])
                .translate(at[0], at[1], at[2]));
    }

    /** Makes the shape; a constructor's complaint about a value becomes an error at this node. */
    private static Primitive made(Fields f, Supplier<Primitive> shape) {
        try {
            return shape.get();
        } catch (IllegalArgumentException e) {
            throw new InputException(f.path(), e.getMessage());
        }
    }

    /** Colors the shape, and gives it the material it names, if any. */
    private Solid color(Fields f, Primitive primitive) {
        Color color = f.color("color", Primitive.DEFAULT_COLOR);
        primitive.setColor(color);
        if (f.has("material")) {
            primitive.setMaterial(materials.id(f.get("material"), color, f.path("material")));
        }
        return primitive;
    }
}
