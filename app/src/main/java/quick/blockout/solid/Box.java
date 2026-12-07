package quick.blockout.solid;

import java.awt.Color;
import quick.blockout.mesh.Mesh;

/** An axis-aligned box centered on the origin in local space. */
public final class Box extends Primitive {

    private final double sizeX;
    private final double sizeY;
    private final double sizeZ;

    public Box(double sizeX, double sizeY, double sizeZ) {
        this(sizeX, sizeY, sizeZ, Transform.IDENTITY);
    }

    public Box(double sizeX, double sizeY, double sizeZ, Transform transform) {
        this(sizeX, sizeY, sizeZ, transform, DEFAULT_COLOR);
    }

    private Box(double sizeX, double sizeY, double sizeZ, Transform transform, Color color) {
        super(transform, color);
        if (!(sizeX > 0 && sizeY > 0 && sizeZ > 0)
                || !Double.isFinite(sizeX) || !Double.isFinite(sizeY) || !Double.isFinite(sizeZ)) {
            throw new IllegalArgumentException("box sizes must be positive and finite");
        }
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
    }

    public double sizeX() {
        return sizeX;
    }

    public double sizeY() {
        return sizeY;
    }

    public double sizeZ() {
        return sizeZ;
    }

    /** A copy of this box moved by (dx, dy, dz). */
    @Override
    public Box translated(double dx, double dy, double dz) {
        return new Box(sizeX, sizeY, sizeZ, transform().translate(dx, dy, dz), color());
    }

    @Override
    public Box withColor(Color color) {
        return new Box(sizeX, sizeY, sizeZ, transform(), color);
    }

    @Override
    protected Mesh localMesh() {
        double[] half = {sizeX / 2, sizeY / 2, sizeZ / 2};
        float[] positions = new float[6 * 4 * 3];
        float[] normals = new float[6 * 4 * 3];
        int[] indices = new int[6 * 6];

        int face = 0;
        for (int axis = 0; axis < 3; axis++) {
            for (int sign : new int[] {1, -1}) {
                // Pick in-face axes u, v with u x v pointing along the face normal,
                // so the corners below run counter-clockwise seen from outside.
                int u = (axis + 1) % 3;
                int v = (axis + 2) % 3;
                if (sign < 0) {
                    int swap = u;
                    u = v;
                    v = swap;
                }
                int[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
                for (int c = 0; c < 4; c++) {
                    int base = (face * 4 + c) * 3;
                    positions[base + axis] = (float) (sign * half[axis]);
                    positions[base + u] = (float) (corners[c][0] * half[u]);
                    positions[base + v] = (float) (corners[c][1] * half[v]);
                    normals[base + axis] = sign;
                }
                int first = face * 4;
                int[] quad = {first, first + 1, first + 2, first, first + 2, first + 3};
                System.arraycopy(quad, 0, indices, face * 6, 6);
                face++;
            }
        }
        return new Mesh(positions, normals, indices);
    }

    @Override
    public String toString() {
        return "Box[" + sizeX + " x " + sizeY + " x " + sizeZ + ", " + transform() + "]";
    }
}
