package quick.blockout.solid;

import eu.mihosoft.jcsg.CSG;
import java.awt.Color;
import java.util.Objects;

/**
 * A basic shape. Subclasses only describe their geometry in local space, as flat faces
 * ({@link #localFaces()}); placing it in the world (a {@link Transform}, which stays
 * inside this package: outside code only sees operations such as {@link #translate}) and
 * coloring it are handled here.
 *
 * <p>Setters change this shape and return it, so calls can be chained:
 * {@code new Box(1, 1, 1).translate(0, 0.5, 0).setColor(red)}. Common setters return
 * {@code Primitive}, so call a subclass's own setters (such as
 * {@link Frustum#setTopOffset}) first in a chain.
 *
 * <p>Through CSG every face keeps the color of the shape it came from. Faces that a
 * subtract cuts out are made from the cutting shape, so they take the cutter's color.
 *
 * <p>New shapes must be written in this package, since {@link #localFaces()} is
 * package-private.
 */
public abstract non-sealed class Primitive extends Solid {

    /** Color of shapes made without one: a light warm beige. */
    public static final Color DEFAULT_COLOR = new Color(217, 204, 184);

    private Transform transform = Transform.IDENTITY;
    private Color color = DEFAULT_COLOR;

    Primitive() {
    }

    public Color color() {
        return color;
    }

    /** Moves this shape by (dx, dy, dz). */
    public Primitive translate(double dx, double dy, double dz) {
        transform = transform.translate(dx, dy, dz);
        return this;
    }

    /** Puts this shape's center at (x, y, z), keeping its scale. */
    public Primitive setPosition(double x, double y, double z) {
        transform = transform.withTranslation(x, y, z);
        return this;
    }

    /** Sets this shape's color; its alpha is ignored. */
    public Primitive setColor(Color color) {
        this.color = Objects.requireNonNull(color, "color");
        return this;
    }

    @Override
    public abstract Primitive copy();

    /** Gives {@code copy} this shape's placement and color; for {@link #copy()}. */
    <T extends Primitive> T withStateOf(T copy) {
        // Private fields of another object are reachable here, but only through a
        // reference typed Primitive, not through the type variable T.
        Primitive target = copy;
        target.transform = transform; // Transform is immutable, so sharing it is safe
        target.color = color;
        return copy;
    }

    /** Placement and color, for subclasses' {@code toString}. */
    String stateText() {
        return transform + ", color #" + String.format("%06x", color.getRGB() & 0xffffff);
    }

    /** The shape in local space, centered on the origin, as the faces of a closed solid. */
    abstract FaceList localFaces();

    @Override
    final CSG toCsg() {
        return Csg.fromFaces(localFaces(), transform, color);
    }
}
