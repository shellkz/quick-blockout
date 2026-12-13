package quick.blockout.solid;

import eu.mihosoft.jcsg.CSG;
import java.awt.Color;
import java.util.Objects;
import quick.blockout.mesh.Mesh;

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
    private int material = Mesh.NO_MATERIAL;

    Primitive() {
    }

    public Color color() {
        return color;
    }

    /** This shape's material id; {@link Mesh#NO_MATERIAL} (0) when it has none. */
    public int material() {
        return material;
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

    /**
     * Turns this shape about its own center by (x, y, z) degrees, replacing any earlier
     * rotation: about the world X axis first, then Y, then Z, counter-clockwise seen from
     * the positive end of each axis. Its position stays where it is.
     */
    public Primitive setRotation(double x, double y, double z) {
        transform = transform.withRotation(x, y, z);
        return this;
    }

    /** The distance from {@code from} to {@code to}, checked to be positive and finite. */
    static double length(double[] from, double[] to) {
        double length = Math.sqrt(sq(to[0] - from[0]) + sq(to[1] - from[1]) + sq(to[2] - from[2]));
        if (!(length > 0) || !Double.isFinite(length)) {
            throw new IllegalArgumentException("from and to must be different finite points");
        }
        return length;
    }

    /**
     * Turns this shape so its local +y runs from {@code from} to {@code to}, and puts its
     * center halfway between them. The local x axis stays horizontal (no roll), so a
     * box's x size stays level. For a shape built centered on the origin with its
     * length along y, the ends of that length land on the two points.
     */
    void placeAlong(double[] from, double[] to) {
        double dx = to[0] - from[0];
        double dy = to[1] - from[1];
        double dz = to[2] - from[2];
        // Rotate X by a, then Y by b: +y goes to (sin a sin b, cos a, sin a cos b).
        double a = Math.toDegrees(Math.atan2(Math.sqrt(dx * dx + dz * dz), dy));
        double b = Math.toDegrees(Math.atan2(dx, dz));
        transform = transform.withRotation(a, b, 0).withTranslation(
                (from[0] + to[0]) / 2, (from[1] + to[1]) / 2, (from[2] + to[2]) / 2);
    }

    private static double sq(double v) {
        return v * v;
    }

    /** Sets this shape's color; its alpha is ignored. */
    public Primitive setColor(Color color) {
        this.color = Objects.requireNonNull(color, "color");
        return this;
    }

    /**
     * Sets this shape's material id, which an engine uses to give its faces a material of
     * its own; {@link Mesh#NO_MATERIAL} (0) for none. Every face keeps it through CSG, as
     * with the color.
     */
    public Primitive setMaterial(int material) {
        if (material < 0) {
            throw new IllegalArgumentException("material must not be negative: " + material);
        }
        this.material = material;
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
        target.material = material;
        return copy;
    }

    /** Placement and color, for subclasses' {@code toString}. */
    String stateText() {
        return transform + ", color #" + String.format("%06x", color.getRGB() & 0xffffff)
                + (material != Mesh.NO_MATERIAL ? ", material " + material : "");
    }

    /** The shape in local space, centered on the origin, as the faces of a closed solid. */
    abstract FaceList localFaces();

    @Override
    final CSG toCsg() {
        return Csg.fromFaces(localFaces(), transform, color, material);
    }
}
