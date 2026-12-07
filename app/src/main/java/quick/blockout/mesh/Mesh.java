package quick.blockout.mesh;

import java.util.Arrays;

/**
 * Immutable triangle mesh: the data every exporter consumes.
 *
 * <p>{@code positions} and {@code normals} hold x, y, z per vertex; {@code indices}
 * holds three vertex indices per triangle, counter-clockwise seen from outside.
 */
public final class Mesh {

    public static final Mesh EMPTY = new Mesh(new float[0], new float[0], new int[0]);

    private final float[] positions;
    private final float[] normals;
    private final int[] indices;

    public Mesh(float[] positions, float[] normals, int[] indices) {
        if (positions.length % 3 != 0) {
            throw new IllegalArgumentException("positions length must be a multiple of 3");
        }
        if (normals.length != positions.length) {
            throw new IllegalArgumentException("normals must have one entry per vertex");
        }
        if (indices.length % 3 != 0) {
            throw new IllegalArgumentException("indices length must be a multiple of 3");
        }
        int vertexCount = positions.length / 3;
        for (int index : indices) {
            if (index < 0 || index >= vertexCount) {
                throw new IllegalArgumentException("index out of range: " + index);
            }
        }
        this.positions = positions.clone();
        this.normals = normals.clone();
        this.indices = indices.clone();
    }

    public int vertexCount() {
        return positions.length / 3;
    }

    public int triangleCount() {
        return indices.length / 3;
    }

    public boolean isEmpty() {
        return indices.length == 0;
    }

    /** Returns a copy; the mesh itself cannot be modified. */
    public float[] positions() {
        return positions.clone();
    }

    /** Returns a copy; the mesh itself cannot be modified. */
    public float[] normals() {
        return normals.clone();
    }

    /** Returns a copy; the mesh itself cannot be modified. */
    public int[] indices() {
        return indices.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Mesh other
                && Arrays.equals(positions, other.positions)
                && Arrays.equals(normals, other.normals)
                && Arrays.equals(indices, other.indices);
    }

    @Override
    public int hashCode() {
        int result = Arrays.hashCode(positions);
        result = 31 * result + Arrays.hashCode(normals);
        return 31 * result + Arrays.hashCode(indices);
    }

    @Override
    public String toString() {
        return "Mesh[vertices=" + vertexCount() + ", triangles=" + triangleCount() + "]";
    }
}
