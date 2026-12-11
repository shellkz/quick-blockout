package quick.blockout.solid;

import eu.mihosoft.jcsg.CSG;
import java.awt.Color;
import quick.blockout.mesh.Mesh;

/**
 * A node in the solid tree: a shape ({@link Primitive}) or a boolean operation on two
 * nodes ({@link Union}, {@link Subtract}, {@link Paint}), or a node that places other
 * nodes ({@link Group}, {@link Mirror}).
 *
 * <p>Nodes are scene objects: setters such as {@link Primitive#translate} change the
 * node itself, so a node changed after it was put into a tree changes that tree too.
 * Use each node in one place only, and {@link #copy()} it to reuse it.
 *
 * <p>Outside this package a solid offers only its settings, the boolean operations and
 * {@link #toMesh()}. How the mesh is computed (CSG with the JCSG library, see
 * {@link Csg}) stays inside: {@link #toCsg()} is package-private, which is also why
 * this is an abstract class rather than an interface, whose methods are always public.
 */
public abstract sealed class Solid permits Primitive, Union, Subtract, Paint, Group, Mirror {

    Solid() {
    }

    /**
     * This node as a JCSG solid, built from its children's. The whole tree stays in CSG
     * form and is turned into a mesh once, in {@link #toMesh()}, so faces are not
     * triangulated (and cut up more) between operations.
     */
    abstract CSG toCsg();

    /** Computes the mesh of this solid and everything below it. */
    public final Mesh toMesh() {
        return Csg.toMesh(toCsg());
    }

    /** A new node joining this solid and {@code other}; neither is changed. */
    public Solid union(Solid other) {
        return new Union(this, other);
    }

    /** A new node with {@code other} cut away from this solid; neither is changed. */
    public Solid subtract(Solid other) {
        return new Subtract(this, other);
    }

    /**
     * A new node: this solid with the part inside {@code region} painted {@code color}
     * (see {@link Paint}); neither solid is changed.
     */
    public Solid paint(Solid region, Color color) {
        return new Paint(this, region, color);
    }

    /** A deep copy: changing the copy, or anything inside it, leaves this one alone. */
    public abstract Solid copy();
}
