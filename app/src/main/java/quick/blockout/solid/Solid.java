package quick.blockout.solid;

/**
 * A node in the solid tree. Nodes only describe the shape; a
 * {@link quick.blockout.builder.MeshBuilder} turns the tree into a mesh.
 *
 * <p>Boolean operations return a new node and never modify this one.
 */
public sealed interface Solid permits Primitive, Union, Subtract {

    default Solid union(Solid other) {
        return new Union(this, other);
    }

    /** Returns this solid with {@code other} cut away. */
    default Solid subtract(Solid other) {
        return new Subtract(this, other);
    }
}
