package quick.blockout.cli;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Prints the rules of the model format and complete examples: everything an agent (or
 * a person) needs before writing a model file for {@code build}.
 */
public final class ExplainCommand implements Command {

    /** Before the commands. */
    private static final String INTRO = """
            quick-blockout: build 3D blockout models from a JSON file of simple shapes,
            then export them as pixel-art sprites (PNG) or an OBJ mesh.

            COMMANDS
            """;

    /** After the commands, then the model format. */
    private static final String MODEL = """
            Without an out path, build writes next to the model file: a "sprites" folder
            for sprite, <model name>.obj for obj.
            Exit code: 0 ok, 1 invalid model (or I/O error), 2 wrong command line.
            Errors start with the JSON path of the problem, for example
              error: solid.union[2].cylinder: radii must be zero or more and finite
            Fix that spot and run build again.

            WORLD
            - Units are meters. y is up; the ground is y = 0.
            - The model's front faces +z. Sprite yaw 0 looks at the front, yaw 90 from +x.
            - Every shape is centered on its own origin; "at" moves its center. To stand
              a shape on the ground, set its center y to half its height.
            - "rotate" turns a shape about its own center; "at" stays its center.
            - Coordinates are in the model's space, except inside a group (see group).

            FILE
              { "solid": <node>, "sprite": { ...settings... }, "materials": [ ... ] }
            "sprite" is optional and only used by build sprite. "materials" is optional
            (see MATERIALS).

            NODES: each node is an object with exactly one key.
              {"box":      {"size": [x, y, z]}}
              {"cylinder": {"radius": r, "height": h, "segments": 12}}
              {"frustum":  {"bottom": [w, d], "top": [w, d], "height": h, "topOffset": [x, z]}}
              {"sphere":   {"radius": r, "segments": 12, "rings": 6}}
              {"union":    [node, node, ...]}      all of them joined
              {"subtract": [node, cutter, ...]}    the first node minus all the others
              {"paint":    {"body": node, "region": node, "color": "#rrggbb", "material": name}}
              {"group":    {"nodes": [node, ...], "at": [x, y, z], "rotate": [x, y, z]}}
              {"mirror":   {"axes": ["x"], "nodes": [node, ...]}}
            Every shape also takes
              "at": [x, y, z]       center position, default [0, 0, 0]
              "rotate": [x, y, z]   degrees, default [0, 0, 0]; see ROTATE
              "color": "#rrggbb"    or [r, g, b] with 0..255; default beige #d9ccb8
              "material": "seat"    optional: the part it belongs to (see MATERIALS)
            box and cylinder can be placed by two end points instead (see FROM / TO).
            cylinder
              Stands along Y: "height" runs from the bottom (-y) to the top (+y). Use
              "bottomRadius" and "topRadius" instead of "radius" for a tapered
              cylinder; a radius of 0 makes a cone.
              Default 12 segments; few segments make a prism (3 = triangular, 6 = hexagonal).
            frustum
              A box whose top may differ in size: widths along x, depths along z.
              top [w, 0] = a gable (roof) prism, top [0, 0] = a pyramid.
              "topOffset" shifts the top's center by [x, z] (default [0, 0]): ramps,
              slanted car cabins.
            paint
              Colors the part of "body" that lies inside "region"; the shape stays the
              body's. For windows, lights and stripes on a surface: make "region" a box
              (or any node) that covers the patch and pokes out past the surface, like
              a cutter. Where the region sticks out of the body, nothing is added.
              Nest paints for several colors: the outer one paints over the inner.
            group
              Moves and turns its nodes as one piece (they are joined, like union).
              Inside a group, positions are relative to the group's origin: build the
              piece around [0, 0, 0], then "at" puts that origin in the model and
              "rotate" turns the piece about it (same rules as ROTATE). Any node can go
              inside, a subtract or another group too. Use it to place a finished
              piece at an angle: a chair turned toward a table, a door left ajar (put
              the hinge at the group's origin).
            mirror
              The nodes plus a mirrored copy across each axis. "x" copies across the
              plane x = 0 (left <-> right, the usual one), "z" front <-> back; ["x", "z"]
              makes four copies (one wheel -> four). The plane goes through the origin
              of the space the mirror is in: the model's, or the enclosing group's.
              Write only one side (e.g. x > 0) and mirror it: both sides stay the same
              when you edit. A part that crosses the plane is just joined with its
              mirror image, so leave centered parts (the body) outside the mirror.
            sphere
              Default 12 x 6. Giving only "segments" sets rings to segments / 2.
              Its bottom is a point: a ball on the ground has its center at y = radius.

            ROTATE
              Degrees about the world axes, applied X first, then Y, then Z. Positive
              turns counter-clockwise seen from the + end of the axis. Sizes are given
              before rotating: a cylinder's "height" stays its length.
              Lay a cylinder or cone down (where its top end then points):
                [90, 0, 0] -> +z (forward)    [-90, 0, 0] -> -z
                [0, 0, -90] -> +x (right)     [0, 0, 90] -> -x
              Tilt: [0, 0, 15] leans the top 15 degrees toward -x. Turn around the
              vertical: [0, 45, 0]. Prefer turning about one axis; with two or more,
              remember the order X, Y, Z.

            FROM / TO: a box or cylinder between two points
              {"cylinder": {"radius": r, "from": [x, y, z], "to": [x, y, z]}}
              {"box":      {"size": [w, t], "from": [x, y, z], "to": [x, y, z]}}
              The length runs from "from" to "to"; the end faces are centered on the
              two points and square to the line. They replace "at", "rotate" and
              "height" (and a box's y size: its "size" is then [width, thickness]).
              A box's width stays level, so a board leaning on a wall lies flat
              against it. A cylinder's "bottomRadius" end is at "from".
              Use them for anything slanted: leaning poles and boards, ladders,
              braces, pipes. Let the ends sink a little into what they rest on (the
              ground, a wall): the tilted end faces leave a gap otherwise.

            MATERIALS: parts an engine can recolor or texture on its own
              Name the part a shape belongs to with "material", such as "seat" or
              "handle"; shapes of one part share the name. A paint can name one too,
              for the patch it paints (without one, the patch keeps the body's).
              Shapes without "material" belong to no part and keep their colors.
              At most 4 parts per model. Give the shapes of one part one color: it
              is the part's default color in the engine (build warns otherwise).
              To fix the order, check the names or set a part's color, list them:
                "materials": [{"name": "seat", "color": "#aa3333"}, {"name": "handle"}]
              Then a shape may only name a listed part. Without the list, parts are
              numbered in the order shapes first name them.
              build sprite then also writes a material map next to each sprite,
              <model name>_yaw045_pitch030_material.png (with --sheet
              <model name>_sheet_material.png): red is the part number times 51
              (0 = no part), green how much of the pixel is edge line, blue its depth
              (for textures laid on in model space). Turn it off with
              "material_map": false in "sprite".

            SPRITE SETTINGS (all optional)
              "size": 64          width and height in pixels; the model is fit to the image
              "ppu": 48           pixels per meter, instead of "size"; the image size follows
                                  the model
              "pitch": 30         degrees looking down: 0 level, 90 straight down
              "directions": 8     views evenly around the model, from the front (8 = every 45 degrees)
              "angles": [[yaw, pitch], ...]   exact views instead of pitch / directions
              "edges": true       dark lines at creases and steps; false suits round models
              "unlit": false      true: colors without lighting, edge lines kept (as --unlit)
              "normal": false     true: also write normal maps (as --normal)
              "material_map": true   write material maps when the model has parts (see MATERIALS)
            Files are named like <model name>_yaw045_pitch030.png.
            For an engine that lights sprites itself (Godot 2D lights), use "unlit" and
            "normal" together: the unlit sprite is the diffuse texture, the
            <model name>_yaw045_pitch030_normal.png next to it the normal map.
            With "size", each model is fit to the image, so the scale differs between
            models. Sizes: 64 for props, 128-256 for vehicles and buildings.
            With "ppu", every model has the same scale, so small things come out small
            (for a game: ppu = tile pixels / tile meters, e.g. 48 px tiles of 1 m -> 48).
            All views of a model share one image size; the width is even. build prints
            the anchor pixel, the center of the model's footprint at its bottom; it is
            the same in every view, so use it as the sprite's pivot in the game engine.
            Do not give both "size" and "ppu".
            build sprite also writes <model name>_meta.json next to the images, for
            engine import scripts: the image files, frame size and order (with --sheet,
            each frame's x in the sheet and "hframes"), the anchor, and the floor
            point: the spot on the ground under the footprint center. For a model that
            hangs above the ground (a mirror, a shelf) the floor point lies below the
            anchor; build prints it then, as the pivot to place the sprite by its floor
            position. With parts, it also lists them (number, name, color), the edge line
            color, for an engine to redraw the lines over a new color, and "depth_range":
            blue 0..255 in the material map is depth -range..+range meters toward the
            camera from the anchor's point in the model.

            TIPS
            - Blockout means a few big shapes, not detail. Keep sizes roughly real, and
              exaggerate the parts that should read at sprite size.
            - Sloped roofs: use a frustum, not "rotate". top [w, 0] makes a gable; add
              "topOffset" to move the ridge to one edge for a single slope.
            - Slanted poles, boards and beams: use "from" / "to", not "rotate"; no
              angles or lengths to work out.
            - Shapes that should join must overlap a little (0.01-0.05 m).
            - A cutter should poke out past the surface it cuts (about 0.05 m), or a thin
              skin may be left.
            - A cut face takes the cutter's color: color a cutter for the inside of the
              hole (dark wheel arches, glass in a window recess). For flush windows or
              lights with no recess, use paint instead.
            - Radii go to the corners of the polygon. A wheel (a cylinder laid along X or
              Z, segments a multiple of 4) has a flat side down; it touches the ground
              when its center is at y = radius * cos(180 / segments degrees).
            - Keep round shapes at 10+ segments when edges are on, or every face gets a line.

            EXAMPLE 1: an arch with a round top (build sprite, 64 px)
            {
              "sprite": {"size": 64, "pitch": 30},
              "solid": {"union": [
                {"subtract": [
                  {"box": {"size": [4, 3, 1], "at": [0, 1.5, 0], "color": "#b8a58c"}},
                  {"box": {"size": [1.96, 1.6, 2], "at": [0, 0.7, 0], "color": "#7a6a58"}},
                  {"cylinder": {"radius": 1, "height": 2, "segments": 16, "rotate": [90, 0, 0],
                                "at": [0, 1.5, 0], "color": "#7a6a58"}}
                ]},
                {"box": {"size": [4.4, 0.4, 1.2], "at": [0, 3.18, 0], "color": "#9c8b76"}}
              ]}
            }

            EXAMPLE 2: a snowman, no edge lines
            {
              "sprite": {"size": 64, "pitch": 30, "edges": false},
              "solid": {"union": [
                {"sphere": {"radius": 0.35, "at": [0, 0.35, 0], "color": "#ebf0f5"}},
                {"sphere": {"radius": 0.22, "at": [0, 0.86, 0], "color": "#ebf0f5"}},
                {"cylinder": {"radius": 0.03, "height": 0.04, "segments": 8, "rotate": [90, 0, 0],
                              "at": [-0.07, 0.93, 0.18], "color": "#1e1e23"}},
                {"cylinder": {"radius": 0.03, "height": 0.04, "segments": 8, "rotate": [90, 0, 0],
                              "at": [0.07, 0.93, 0.18], "color": "#1e1e23"}},
                {"cylinder": {"bottomRadius": 0.035, "topRadius": 0, "height": 0.15,
                              "segments": 8, "rotate": [90, 0, 0],
                              "at": [0, 0.86, 0.225], "color": "#e67828"}}
              ]}
            }

            EXAMPLE 3: a table, seen from four sides only
            {
              "sprite": {"size": 64, "angles": [[0, 45], [90, 45], [180, 45], [270, 45]]},
              "solid": {"union": [
                {"box": {"size": [1.2, 0.06, 0.8], "at": [0, 0.72, 0], "color": "#8a5a36"}},
                {"box": {"size": [0.06, 0.71, 0.06], "at": [-0.54, 0.355, -0.34], "color": "#6e4528"}},
                {"box": {"size": [0.06, 0.71, 0.06], "at": [0.54, 0.355, -0.34], "color": "#6e4528"}},
                {"box": {"size": [0.06, 0.71, 0.06], "at": [-0.54, 0.355, 0.34], "color": "#6e4528"}},
                {"box": {"size": [0.06, 0.71, 0.06], "at": [0.54, 0.355, 0.34], "color": "#6e4528"}}
              ]}
            }
            """;

    private final List<Command> others;

    /**
     * @param others the other commands, described in the COMMANDS section after this
     *               one; their usage and options come from the commands themselves
     */
    public ExplainCommand(List<Command> others) {
        this.others = List.copyOf(others);
    }

    /** The whole text: intro, every command with its options, then the model format. */
    String text() {
        List<Command> all = new ArrayList<>();
        all.add(this);
        all.addAll(others);
        return INTRO + CommandHelp.describe(all) + MODEL;
    }

    @Override
    public String name() {
        return "explain";
    }

    @Override
    public String arguments() {
        return "";
    }

    @Override
    public String summary() {
        return "print the model format, rules and examples";
    }

    @Override
    public void run(List<String> args, PrintStream out) {
        if (!args.isEmpty()) {
            throw new UsageException("explain takes no arguments");
        }
        out.print(text());
    }
}
