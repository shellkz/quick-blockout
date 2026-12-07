package quick.blockout.exporter;

import java.io.IOException;
import java.nio.file.Path;
import quick.blockout.mesh.Mesh;

/** Writes a mesh to some output format. */
public interface Exporter {

    void export(Mesh mesh, Path out) throws IOException;
}
