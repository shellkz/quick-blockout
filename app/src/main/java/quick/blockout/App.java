package quick.blockout;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import quick.blockout.builder.JcsgMeshBuilder;
import quick.blockout.builder.MeshBuilder;
import quick.blockout.exporter.Exporter;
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
        Exporter sprites = new SpriteExporter(64, angles);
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
     * A chair standing on y = 0, facing +z, 1.5 units wide (x) and 1 deep (z). The back
     * reaches 3 units above the ground and is two posts (the back legs carried up)
     * joined by one rail near the top.
     */
    static Solid buildChair() {
        double seatThickness = 0.25;
        double seatHeight = 1 + seatThickness; // ground to top of seat: raised by one seat thickness
        double top = 3;                         // ground to top of back
        double seatWidth = 1.3;                 // along x
        double seatDepth = 1.3;                   // along z
        double legSize = 0.25;
        double railHeight = 0.5;
        double railGap = 0.15;                  // from the top of the posts down to the rail

        double legOffsetX = (seatWidth - legSize) / 2;
        double legOffsetZ = (seatDepth - legSize) / 2;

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

        // One rail across the posts, near the top.
        double railCenter = top - railGap - railHeight / 2;
        return chair.union(new Box(seatWidth, railHeight, legSize)
                .translated(0, railCenter, -legOffsetZ));
    }
}
