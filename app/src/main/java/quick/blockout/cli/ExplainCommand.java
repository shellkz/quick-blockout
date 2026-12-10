package quick.blockout.cli;

import java.io.PrintStream;
import java.util.List;

/**
 * Prints the rules of the model format and complete examples: everything an agent (or
 * a person) needs before writing a model file for {@code build}.
 */
public final class ExplainCommand implements Command {

    static final String TEXT = """
            quick-blockout: build 3D blockout models from a JSON file of simple shapes,
            then export them as pixel-art sprites (PNG) or an OBJ mesh.

            COMMANDS
              quick-blockout explain                                  this text
              quick-blockout build sprite <model.json> [out-dir] [--preview [file.png]] [--ppu <n>] [--sheet]
                                                                      one PNG per view angle
              quick-blockout build obj <model.json> [out.obj] [--preview [file.png]] [--ppu <n>]
                                                                      mesh for Blender etc.
              quick-blockout demo [out-dir]                           built-in example models
            Without an out path, build writes next to the model file: a "sprites" folder
            for sprite, <model name>.obj for obj.
            --preview also writes a preview image: front, 45 degrees and side views side
            by side, enlarged to at least 256 px each, for a quick look. It goes to the
            given .png file, or else to <model name>_preview.png next to the output. Give
            a file outside the game project, so the engine does not import it.
            --sheet writes one sprite sheet, <out-dir>/<model name>_sheet.png, instead of one
            PNG per view: the views in one row, left to right in the order of the angles
            (yaw 0, 45, 90, ... by default), all the same size, no gaps. In Godot, set the
            Sprite2D's hframes to the number of views. build lists the frame order.
            --ppu <n> renders at n pixels per meter (see SPRITE SETTINGS), overriding the
            file's "size" or "ppu". Use it when a project needs one scale for all models.
            Exit code: 0 ok, 1 invalid model (or I/O error), 2 wrong command line.
            Errors start with the JSON path of the problem, for example
              error: solid.union[2].cylinder: radii must be zero or more and finite
            Fix that spot and run build again.

            WORLD
            - Units are meters. y is up; the ground is y = 0.
            - The model's front faces +z. Sprite yaw 0 looks at the front, yaw 90 from +x.
            - Every shape is centered on its own origin; "at" moves its center. To stand
              a shape on the ground, set its center y to half its height.
            - There is no rotation: shapes only stand along Y or lie along X or Z.

            FILE
              { "solid": <node>, "sprite": { ...settings... } }
            "sprite" is optional and only used by build sprite.

            NODES: each node is an object with exactly one key.
              {"box":      {"size": [x, y, z]}}
              {"cylinder": {"radius": r, "height": h, "axis": "Y", "segments": 12}}
              {"frustum":  {"bottom": [w, d], "top": [w, d], "height": h, "topOffset": [x, z]}}
              {"sphere":   {"radius": r, "segments": 12, "rings": 6}}
              {"union":    [node, node, ...]}      all of them joined
              {"subtract": [node, cutter, ...]}    the first node minus all the others
            Every shape also takes
              "at": [x, y, z]       center position, default [0, 0, 0]
              "color": "#rrggbb"    or [r, g, b] with 0..255; default beige #d9ccb8
            cylinder
              "height" is the length along "axis" ("X", "Y" or "Z"; default "Y").
              Use "bottomRadius" and "topRadius" instead of "radius" for a tapered
              cylinder; a radius of 0 makes a cone. "bottom" is the negative end of the
              axis, so with axis "Z" and topRadius 0 the tip points forward (+z).
              Default 12 segments; few segments make a prism (3 = triangular, 6 = hexagonal).
            frustum
              A box whose top may differ in size: widths along x, depths along z.
              top [w, 0] = a gable (roof) prism, top [0, 0] = a pyramid.
              "topOffset" shifts the top's center by [x, z] (default [0, 0]): ramps,
              slanted car cabins.
            sphere
              Default 12 x 6. Giving only "segments" sets rings to segments / 2.
              Its bottom is a point: a ball on the ground has its center at y = radius.

            SPRITE SETTINGS (all optional)
              "size": 64          width and height in pixels; the model is fit to the image
              "ppu": 48           pixels per meter, instead of "size"; the image size follows
                                  the model
              "pitch": 30         degrees looking down: 0 level, 90 straight down
              "directions": 8     views evenly around the model, from the front (8 = every 45 degrees)
              "angles": [[yaw, pitch], ...]   exact views instead of pitch / directions
              "edges": true       dark lines at creases and steps; false suits round models
            Files are named like <model name>_yaw045_pitch030.png.
            With "size", each model is fit to the image, so the scale differs between
            models. Sizes: 64 for props, 128-256 for vehicles and buildings.
            With "ppu", every model has the same scale, so small things come out small
            (for a game: ppu = tile pixels / tile meters, e.g. 48 px tiles of 1 m -> 48).
            All views of a model share one image size; the width is even. build prints
            the anchor pixel, the center of the model's footprint at its bottom; it is
            the same in every view, so use it as the sprite's pivot in the game engine.
            Do not give both "size" and "ppu".

            TIPS
            - Blockout means a few big shapes, not detail. Keep sizes roughly real, and
              exaggerate the parts that should read at sprite size.
            - Shapes that should join must overlap a little (0.01-0.05 m).
            - A cutter should poke out past the surface it cuts (about 0.05 m), or a thin
              skin may be left.
            - A cut face takes the cutter's color: color a cutter for the inside of the
              hole (dark wheel arches, glass in a window recess).
            - Radii go to the corners of the polygon. A wheel (cylinder along X or Z with
              segments a multiple of 4) has a flat side down; it touches the ground when
              its center is at y = radius * cos(180 / segments degrees).
            - Keep round shapes at 10+ segments when edges are on, or every face gets a line.

            EXAMPLE 1: an arch with a round top (build sprite, 64 px)
            {
              "sprite": {"size": 64, "pitch": 30},
              "solid": {"union": [
                {"subtract": [
                  {"box": {"size": [4, 3, 1], "at": [0, 1.5, 0], "color": "#b8a58c"}},
                  {"box": {"size": [1.96, 1.6, 2], "at": [0, 0.7, 0], "color": "#7a6a58"}},
                  {"cylinder": {"radius": 1, "height": 2, "axis": "Z", "segments": 16,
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
                {"cylinder": {"radius": 0.03, "height": 0.04, "axis": "Z", "segments": 8,
                              "at": [-0.07, 0.93, 0.18], "color": "#1e1e23"}},
                {"cylinder": {"radius": 0.03, "height": 0.04, "axis": "Z", "segments": 8,
                              "at": [0.07, 0.93, 0.18], "color": "#1e1e23"}},
                {"cylinder": {"bottomRadius": 0.035, "topRadius": 0, "height": 0.15,
                              "axis": "Z", "segments": 8,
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
        out.print(TEXT);
    }
}
