package quick.blockout.solid;

import java.util.ArrayList;
import java.util.List;

import eu.mihosoft.jcsg.CSG;

/**
 * Its children joined, then moved and turned as one piece. The children are placed in
 * the group's own space: {@link #setPosition} puts the group's origin somewhere in its
 * parent's space, and {@link #setRotation} turns the group about that origin.
 *
 * <p>Not a shape and not a boolean operation: it adds no geometry, it only places what
 * is inside it. With one child it simply moves that child, whatever it is (a subtract,
 * a paint, another group).
 *
 * <p>Like {@link Primitive}, the setters change this group and return it.
 */
public final class Group extends Solid {

    private final List<Solid> children;
    private Transform transform = Transform.IDENTITY;

    /** A group of {@code children}, at least one. */
    public Group(List<? extends Solid> children) {
        if (children.isEmpty()) {
            throw new IllegalArgumentException("a group needs at least one child");
        }
        this.children = List.copyOf(children);
    }

    public Group(Solid... children) {
        this(List.of(children));
    }

    public List<Solid> children() {
        return children;
    }

    /** Moves this group by (dx, dy, dz). */
    public Group translate(double dx, double dy, double dz) {
        transform = transform.translate(dx, dy, dz);
        return this;
    }

    /** Puts this group's origin at (x, y, z), keeping its rotation. */
    public Group setPosition(double x, double y, double z) {
        transform = transform.withTranslation(x, y, z);
        return this;
    }

    /**
     * Turns this group about its origin by (x, y, z) degrees, replacing any earlier
     * rotation; same order and direction as {@link Primitive#setRotation}.
     */
    public Group setRotation(double x, double y, double z) {
        transform = transform.withRotation(x, y, z);
        return this;
    }

    @Override
    CSG toCsg() {
        CSG result = children.get(0).toCsg();
        for (int i = 1; i < children.size(); i++) {
            result = result.union(children.get(i).toCsg());
        }
        return Csg.transformed(result, transform);
    }

    @Override
    public Group copy() {
        List<Solid> copies = new ArrayList<>(children.size());
        for (Solid child : children) {
            copies.add(child.copy());
        }
        Group copy = new Group(copies);
        copy.transform = transform;
        return copy;
    }

    @Override
    public String toString() {
        return "Group[" + transform + ", " + children + "]";
    }
}
