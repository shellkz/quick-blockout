package quick.blockout.solid;

import java.awt.Color;
import java.util.Objects;
import quick.blockout.mesh.Mesh;

/**
 * A basic shape. Subclasses only describe their geometry in local space;
 * placing it in the world is handled here through the {@link Transform}, and each
 * shape carries one color.
 *
 * <p>Through CSG every face keeps the color of the shape it came from. Faces that a
 * subtract cuts out are made from the cutting shape, so they take the cutter's color.
 */
public abstract non-sealed class Primitive implements Solid {

    /** Color of shapes made without one: a light warm beige. */
    public static final Color DEFAULT_COLOR = new Color(217, 204, 184);

    private final Transform transform;
    private final Color color;

    protected Primitive(Transform transform, Color color) {
        this.transform = Objects.requireNonNull(transform, "transform");
        this.color = Objects.requireNonNull(color, "color");
    }

    public Transform transform() {
        return transform;
    }

    public Color color() {
        return color;
    }

    /** A copy of this shape moved by (dx, dy, dz); subclasses return their own type. */
    public abstract Primitive translated(double dx, double dy, double dz);

    /** A copy of this shape in {@code color}; its alpha is ignored. */
    public abstract Primitive withColor(Color color);

    /** The shape in local space, centered on the origin, as a closed mesh. */
    protected abstract Mesh localMesh();

    /** The shape in world space, every vertex in this shape's color. */
    public final Mesh toMesh() {
        return transform.apply(localMesh())
                .withColor(color.getRed() / 255f, color.getGreen() / 255f, color.getBlue() / 255f);
    }
}
