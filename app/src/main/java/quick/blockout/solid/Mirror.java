package quick.blockout.solid;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import eu.mihosoft.jcsg.CSG;

/**
 * Its children joined, plus a mirrored copy across each of the given axes: across x,
 * a part at x = 0.8 gets a twin at x = -0.8. Two axes give four copies, three give eight.
 *
 * <p>The mirror planes go through the origin of the space this node sits in (the
 * model's, or that of the {@link Group} around it), not through the children's own
 * centers. Put only one side's parts in: a part that crosses a plane is simply joined
 * with its own mirror image.
 */
public final class Mirror extends Solid {

    /** A world axis to mirror across: the plane through the origin square to it. */
    public enum Axis {
        X, Y, Z
    }

    private final List<Solid> children;
    private final List<Axis> axes;

    /** Mirrors {@code children} (at least one) across each of {@code axes} (at least one, no repeats). */
    public Mirror(List<? extends Solid> children, List<Axis> axes) {
        if (children.isEmpty()) {
            throw new IllegalArgumentException("a mirror needs at least one child");
        }
        if (axes.isEmpty()) {
            throw new IllegalArgumentException("a mirror needs at least one axis");
        }
        if (axes.stream().distinct().count() != axes.size()) {
            throw new IllegalArgumentException("each axis can be given only once: " + axes);
        }
        this.children = List.copyOf(children);
        this.axes = List.copyOf(axes);
        this.children.forEach(Objects::requireNonNull);
    }

    public List<Solid> children() {
        return children;
    }

    public List<Axis> axes() {
        return axes;
    }

    @Override
    CSG toCsg() {
        CSG result = children.get(0).toCsg();
        for (int i = 1; i < children.size(); i++) {
            result = result.union(children.get(i).toCsg());
        }
        for (Axis axis : axes) {
            result = result.union(Csg.transformed(result, Transform.mirror(axis.ordinal())));
        }
        return result;
    }

    @Override
    public Mirror copy() {
        List<Solid> copies = new ArrayList<>(children.size());
        for (Solid child : children) {
            copies.add(child.copy());
        }
        return new Mirror(copies, axes);
    }

    @Override
    public String toString() {
        return "Mirror[" + axes + ", " + children + "]";
    }
}
