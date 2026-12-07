package quick.blockout.builder;

import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Solid;

/** Evaluates a solid tree into a single mesh. */
public interface MeshBuilder {

    Mesh build(Solid root);
}
