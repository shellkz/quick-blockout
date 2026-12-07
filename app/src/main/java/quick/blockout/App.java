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
        // A wall with a doorway cut out, plus a block on top.
        Solid wall = new Box(4, 3, 1);
        Solid doorway = new Box(2, 2, 2).translated(0, -0.5, 0);
        Solid cap = new Box(4.4, 0.4, 1.2).translated(0, 1.7, 0);
        Solid model = wall.subtract(doorway).union(cap);

        MeshBuilder builder = new JcsgMeshBuilder();
        Mesh mesh = builder.build(model);

        Path out = Path.of(args.length > 0 ? args[0] : "out/arch.obj");
        Exporter exporter = new ObjExporter();
        exporter.export(mesh, out);
        System.out.println(mesh + " -> " + out.toAbsolutePath());
    }
}
