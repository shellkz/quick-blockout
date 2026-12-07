package quick.blockout.mesh;

import java.util.Arrays;

/**
 * Immutable triangle mesh: the data every exporter consumes.
 *
 * <p>{@code positions} and {@code normals} hold x, y, z per vertex; {@code colors} holds
 * r, g, b in 0..1 per vertex; {@code indices} holds three vertex indices per triangle,
 * counter-clockwise seen from outside.
 */
public final class Mesh {

    /** Color of vertices made without one. */
    public static final float[] DEFAULT_COLOR = {1, 1, 1};

    public static final Mesh EMPTY = new Mesh(new float[0], new float[0], new int[0]);

    private final float[] positions;
    private final float[] normals;
    private final float[] colors;
    private final int[] indices;

    /** A mesh whose vertices all have {@link #DEFAULT_COLOR}. */
    public Mesh(float[] positions, float[] normals, int[] indices) {
        this(positions, normals, fill(positions.length / 3, DEFAULT_COLOR), indices);
    }

    public Mesh(float[] positions, float[] normals, float[] colors, int[] indices) {
        if (positions.length % 3 != 0) {
            throw new IllegalArgumentException("positions length must be a multiple of 3");
        }
        if (normals.length != positions.length) {
            throw new IllegalArgumentException("normals must have one entry per vertex");
        }
        if (colors.length != positions.length) {
            throw new IllegalArgumentException("colors must have one entry per vertex");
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
        this.colors = colors.clone();
        this.indices = indices.clone();
    }

    /** This mesh with every vertex set to one color (r, g, b in 0..1). */
    public Mesh withColor(float r, float g, float b) {
        return new Mesh(positions, normals, fill(vertexCount(), new float[] {r, g, b}), indices);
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
    public float[] colors() {
        return colors.clone();
    }

    /** Returns a copy; the mesh itself cannot be modified. */
    public int[] indices() {
        return indices.clone();
    }

    private static float[] fill(int vertexCount, float[] rgb) {
        float[] result = new float[vertexCount * 3];
        for (int v = 0; v < vertexCount; v++) {
            System.arraycopy(rgb, 0, result, v * 3, 3);
        }
        return result;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Mesh other
                && Arrays.equals(positions, other.positions)
                && Arrays.equals(normals, other.normals)
                && Arrays.equals(colors, other.colors)
                && Arrays.equals(indices, other.indices);
    }

    @Override
    public int hashCode() {
        int result = Arrays.hashCode(positions);
        result = 31 * result + Arrays.hashCode(normals);
        result = 31 * result + Arrays.hashCode(colors);
        return 31 * result + Arrays.hashCode(indices);
    }

    @Override
    public String toString() {
        return "Mesh[vertices=" + vertexCount() + ", triangles=" + triangleCount() + "]";
    }
}
