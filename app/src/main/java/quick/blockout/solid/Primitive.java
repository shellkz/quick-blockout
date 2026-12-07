package quick.blockout.solid;

import java.util.Objects;
import quick.blockout.mesh.Mesh;

/**
 * A basic shape. Subclasses only describe their geometry in local space;
 * placing it in the world is handled here through the {@link Transform}.
 */
public abstract non-sealed class Primitive implements Solid {

    private final Transform transform;

    protected Primitive(Transform transform) {
        this.transform = Objects.requireNonNull(transform, "transform");
    }

    public Transform transform() {
        return transform;
    }

    /** The shape in local space, centered on the origin, as a closed mesh. */
    protected abstract Mesh localMesh();

    /** The shape in world space. */
    public final Mesh toMesh() {
        return transform.apply(localMesh());
    }
}
