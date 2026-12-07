package quick.blockout.cli;

import java.awt.Color;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import quick.blockout.solid.Axis;
import quick.blockout.solid.Box;
import quick.blockout.solid.Cylinder;
import quick.blockout.solid.Frustum;
import quick.blockout.solid.Primitive;
import quick.blockout.solid.Solid;
import quick.blockout.solid.Sphere;
import quick.blockout.solid.Transform;

/**
 * Turns the JSON form of a solid tree into a {@link Solid}. Each node is an object with
 * exactly one key, the node type:
 *
 * <pre>
 * {"box": {...}}  {"cylinder": {...}}  {"frustum": {...}}  {"sphere": {...}}
 * {"union": [node, ...]}  {"subtract": [node, cutter, ...]}
 * </pre>
 *
 * Shapes also take "at" (center) and "color". Value checks are left to the shapes'
 * constructors; their messages are passed on with the node's path in front.
 */
public final class SolidJson {

    public static final int DEFAULT_CYLINDER_SEGMENTS = 12;

    private static final List<String> TYPES =
            List.of("box", "cylinder", "frustum", "sphere", "union", "subtract");

    private static final List<String> BOX = List.of("size", "at", "color");
    private static final List<String> CYLINDER = List.of("radius", "bottomRadius", "topRadius",
            "height", "axis", "segments", "at", "color");
    private static final List<String> FRUSTUM = List.of("bottom", "top", "height", "topOffset",
            "at", "color");
    private static final List<String> SPHERE = List.of("radius", "segments", "rings", "at", "color");

    private SolidJson() {
    }

    /** Reads the node {@code value}, found at {@code path} in the file. */
    public static Solid parse(Object value, String path) {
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
            case "box" -> box(new Fields(body, bodyPath, BOX));
            case "cylinder" -> cylinder(new Fields(body, bodyPath, CYLINDER));
            case "frustum" -> frustum(new Fields(body, bodyPath, FRUSTUM));
            case "sphere" -> sphere(new Fields(body, bodyPath, SPHERE));
            default -> throw new InputException(path, "unknown node \"" + type + "\" (expected one of "
                    + String.join(", ", TYPES) + ")");
        };
    }

    /** All children joined, folded left. */
    private static Solid union(Object body, String path) {
        List<Object> children = Fields.array(body, path);
        if (children.isEmpty()) {
            throw new InputException(path, "union needs at least one node");
        }
        Solid result = parse(children.get(0), path + "[0]");
        for (int i = 1; i < children.size(); i++) {
            result = result.union(parse(children.get(i), path + "[" + i + "]"));
        }
        return result;
    }

    /** The first child minus every other one. */
    private static Solid subtract(Object body, String path) {
        List<Object> children = Fields.array(body, path);
        if (children.size() < 2) {
            throw new InputException(path, "subtract needs a node and at least one cutter");
        }
        Solid result = parse(children.get(0), path + "[0]");
        for (int i = 1; i < children.size(); i++) {
            result = result.subtract(parse(children.get(i), path + "[" + i + "]"));
        }
        return result;
    }

    private static Solid box(Fields f) {
        double[] size = f.numbers("size", 3);
        return place(f, () -> new Box(size[0], size[1], size[2]));
    }

    private static Solid cylinder(Fields f) {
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
        double height = f.number("height");
        int segments = f.integer("segments", DEFAULT_CYLINDER_SEGMENTS);
        Axis axis = axis(f);
        return place(f, () -> new Cylinder(bottom, top, height, segments, axis, Transform.IDENTITY));
    }

    private static Solid frustum(Fields f) {
        double[] bottom = f.numbers("bottom", 2);
        double[] top = f.numbers("top", 2);
        double height = f.number("height");
        double[] offset = f.numbers("topOffset", 0, 0);
        return place(f, () -> new Frustum(bottom[0], bottom[1], top[0], top[1], height,
                offset[0], offset[1], Transform.IDENTITY));
    }

    private static Solid sphere(Fields f) {
        double radius = f.number("radius");
        int segments = f.integer("segments", Sphere.DEFAULT_SEGMENTS);
        int rings = f.integer("rings", f.has("segments")
                ? Math.max(2, segments / 2) : Sphere.DEFAULT_RINGS);
        return place(f, () -> new Sphere(radius, segments, rings));
    }

    private static Axis axis(Fields f) {
        String name = f.string("axis", "Y");
        try {
            return Axis.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InputException(f.path("axis"), "expected \"X\", \"Y\" or \"Z\", got \"" + name + "\"");
        }
    }

    /**
     * Makes the shape, then moves it to "at" and colors it. A constructor's complaint
     * about a value becomes an error at this node's path.
     */
    private static Solid place(Fields f, Supplier<Primitive> shape) {
        double[] at = f.numbers("at", 0, 0, 0);
        Primitive primitive;
        try {
            primitive = shape.get();
        } catch (IllegalArgumentException e) {
            throw new InputException(f.path(), e.getMessage());
        }
        Color color = f.color("color", Primitive.DEFAULT_COLOR);
        return primitive.translated(at[0], at[1], at[2]).withColor(color);
    }
}
