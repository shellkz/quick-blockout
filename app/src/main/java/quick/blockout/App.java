package quick.blockout;

import java.io.IOException;
import java.nio.file.Path;
import quick.blockout.builder.JcsgMeshBuilder;
import quick.blockout.builder.MeshBuilder;
import quick.blockout.exporter.Exporter;
import quick.blockout.exporter.ObjExporter;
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

        System.out.println("written to " + outDir.toAbsolutePath());
    }

    /** A wall with a doorway cut out, plus a block on top. */
    static Solid buildArch() {
        Solid wall = new Box(4, 3, 1);
        Solid doorway = new Box(2, 2, 2).translated(0, -0.5, 0);
        Solid cap = new Box(4.4, 0.4, 1.2).translated(0, 1.7, 0);
        return wall.subtract(doorway).union(cap);
    }

    /** A chair with four legs and a backrest, standing on y = 0, facing +z. Units are meters. */
    static Solid buildChair() {
        double seatSize = 0.45;
        double seatThickness = 0.05;
        double seatHeight = 0.45;
        double legSize = 0.05;
        double backHeight = 0.45;
        double backThickness = 0.05;

        // Seat centered on the seat height, so legs and backrest overlap it a little.
        Solid chair = new Box(seatSize, seatThickness, seatSize).translated(0, seatHeight, 0);

        double legOffset = (seatSize - legSize) / 2;
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                Box leg = new Box(legSize, seatHeight, legSize)
                        .translated(sx * legOffset, seatHeight / 2, sz * legOffset);
                chair = chair.union(leg);
            }
        }

        double backOffset = (seatSize - backThickness) / 2;
        Box back = new Box(seatSize, backHeight, backThickness)
                .translated(0, seatHeight + backHeight / 2, -backOffset);
        return chair.union(back);
    }
}
