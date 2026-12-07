package quick.blockout.solid;

import quick.blockout.mesh.Mesh;

/**
 * Scale, then translate: {@code p' = scale * p + translation}, per axis.
 * Scale factors must be positive (a negative one would turn the mesh inside out).
 */
public record Transform(double tx, double ty, double tz, double sx, double sy, double sz) {

    public static final Transform IDENTITY = new Transform(0, 0, 0, 1, 1, 1);

    public Transform {
        for (double v : new double[] {tx, ty, tz}) {
            if (!Double.isFinite(v)) {
                throw new IllegalArgumentException("translation must be finite");
            }
        }
        for (double v : new double[] {sx, sy, sz}) {
            if (!(v > 0) || !Double.isFinite(v)) {
                throw new IllegalArgumentException("scale must be positive and finite");
            }
        }
    }

    public static Transform translation(double x, double y, double z) {
        return IDENTITY.translate(x, y, z);
    }

    public static Transform scaling(double x, double y, double z) {
        return IDENTITY.scale(x, y, z);
    }

    /** This transform followed by a move of (dx, dy, dz). */
    public Transform translate(double dx, double dy, double dz) {
        return new Transform(tx + dx, ty + dy, tz + dz, sx, sy, sz);
    }

    /** This transform followed by a scale about the origin. */
    public Transform scale(double fx, double fy, double fz) {
        return new Transform(tx * fx, ty * fy, tz * fz, sx * fx, sy * fy, sz * fz);
    }

    public Mesh apply(Mesh mesh) {
        float[] positions = mesh.positions();
        float[] normals = mesh.normals();
        for (int i = 0; i < positions.length; i += 3) {
            positions[i] = (float) (positions[i] * sx + tx);
            positions[i + 1] = (float) (positions[i + 1] * sy + ty);
            positions[i + 2] = (float) (positions[i + 2] * sz + tz);

            // Normals scale by the inverse, then are renormalized.
            double nx = normals[i] / sx;
            double ny = normals[i + 1] / sy;
            double nz = normals[i + 2] / sz;
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length > 0) {
                normals[i] = (float) (nx / length);
                normals[i + 1] = (float) (ny / length);
                normals[i + 2] = (float) (nz / length);
            }
        }
        return new Mesh(positions, normals, mesh.colors(), mesh.indices());
    }
}
