package quick.blockout;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import quick.blockout.builder.JcsgMeshBuilder;
import quick.blockout.builder.MeshBuilder;
import quick.blockout.exporter.EdgeOutline;
import quick.blockout.exporter.Exporter;
import quick.blockout.exporter.GradientAxis;
import quick.blockout.exporter.ObjExporter;
import quick.blockout.exporter.SpriteExporter;
import quick.blockout.exporter.ViewAngle;
import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Box;
import quick.blockout.solid.Solid;

public class App {

    public static void main(String[] args) throws IOException {
        Path outDir = Path.of(args.length > 0 ? args[0] : "out");
        MeshBuilder builder = new JcsgMeshBuilder();
        Exporter exporter = new ObjExporter();

        Solid arch = buildArch();
        Mesh archMesh = builder.build(arch);
        exporter.export(archMesh, outDir.resolve("arch.obj"));
        System.out.println("arch:  " + archMesh);

        Solid chair = buildChair();
        Mesh chairMesh = builder.build(chair);
        exporter.export(chairMesh, outDir.resolve("chair.obj"));
        System.out.println("chair: " + chairMesh);

        // Looking down 45 degrees, from 8 directions around the chair, every 45 degrees.
        List<ViewAngle> angles = new ArrayList<>();
        for (int yaw = 0; yaw < 360; yaw += 45) {
            angles.add(new ViewAngle(yaw, 60));
        }
        Color shadow = new Color(40, 45, 60);
        Exporter sprites = new SpriteExporter(64, angles)
                .withAxisGradient(GradientAxis.Y, shadow, 0.2, 4)  // darker toward the floor
                //.withAxisGradient(GradientAxis.Z, shadow, 0.2, 1)  // a little darker toward the back
                .withDepthShading(shadow, 0.2,  4)
                .withEdges(new Color(30, 25, 35), 1, 0.7, EdgeOutline.NONE)  // color, thickness, strength, outline
                .withAlphaCutoff(0.5);
        sprites.export(chairMesh, outDir.resolve("chair_sprites"));

        System.out.println("written to " + outDir.toAbsolutePath());
    }

    /** A wall with a doorway cut out, plus a block on top. */
    static Solid buildArch() {
        Solid wall = new Box(4, 3, 1);
        Solid doorway = new Box(2, 2, 2).translated(0, -0.5, 0);
        Solid cap = new Box(4.4, 0.4, 1.2).translated(0, 1.7, 0);
        return wall.subtract(doorway).union(cap);
    }

    /**
     * A chair standing on y = 0, facing +z, in meters. The back is two posts (the back
     * legs carried up) joined by one rail near the top. Legs and rail sit inset from the
     * seat edges and post faces, so the surfaces step in and out.
     *
     * <p>Sizes are written in design units and scaled by {@code u} to a roughly real
     * size (seat about 0.45 m high); proportions are exaggerated for pixel-art sprites.
     */
    static Solid buildChair() {
        double u = 0.36;                              // meters per design unit
        double seatThickness = 0.25 * u;
        double seatHeight = 1.25 * u;                 // ground to top of seat
        double top = 3 * u;                           // ground to top of back
        double seatWidth = 1.3 * u;                   // along x
        double seatDepth = 1.3 * u;                   // along z
        double legSize = 0.25 * u;
        double legInset = 0.1 * u;                    // from the seat edge to the leg
        double railHeight = 0.5 * u;
        double railThickness = legSize / 2;           // thinner than the posts, so it sits recessed
        double railGap = 0.15 * u;                    // from the top of the posts down to the rail

        double legOffsetX = seatWidth / 2 - legInset - legSize / 2;
        double legOffsetZ = seatDepth / 2 - legInset - legSize / 2;

        Solid chair = new Box(seatWidth, seatThickness, seatDepth)
                .translated(0, seatHeight - seatThickness / 2, 0);

        // Front legs reach a little into the seat so the union joins them.
        double frontLegHeight = seatHeight - seatThickness / 2;
        for (int sx : new int[] {-1, 1}) {
            chair = chair.union(new Box(legSize, frontLegHeight, legSize)
                    .translated(sx * legOffsetX, frontLegHeight / 2, legOffsetZ));
        }

        // Back legs run from the ground to the top and form the posts of the back.
        for (int sx : new int[] {-1, 1}) {
            chair = chair.union(new Box(legSize, top, legSize)
                    .translated(sx * legOffsetX, top / 2, -legOffsetZ));
        }

        // One rail near the top, running from post center to post center and centered
        // on the posts' depth, so it is set in from the posts on every side.
        double railCenter = top - railGap - railHeight / 2;
        return chair.union(new Box(2 * legOffsetX, railHeight, railThickness)
                .translated(0, railCenter, -legOffsetZ));
    }
}
