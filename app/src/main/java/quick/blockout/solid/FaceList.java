package quick.blockout.solid;

import java.util.ArrayList;
import java.util.List;
import quick.blockout.mesh.Mesh;

/**
 * Collects flat convex faces and turns them into a {@link Mesh}. Each face gets its own
 * vertices and a flat normal, so edges stay sharp.
 *
 * <p>Repeated corners are merged, so a quad whose top edge has shrunk to a point
 * becomes a triangle; faces left with no area are dropped. CSG cannot handle faces
 * without area, so shapes that taper to an edge or point rely on this.
 */
final class FaceList {

    /** Corners closer than this are treated as one. */
    private static final double MERGE_DISTANCE = 1e-9;

    private final List<double[]> positions = new ArrayList<>();
    private final List<double[]> normals = new ArrayList<>();
    private final List<Integer> indices = new ArrayList<>();

    /** Adds a flat convex face; corners counter-clockwise seen from outside. */
    void add(double[]... corners) {
        List<double[]> unique = new ArrayList<>(corners.length);
        for (double[] corner : corners) {
            if (unique.isEmpty() || !same(unique.get(unique.size() - 1), corner)) {
                unique.add(corner);
            }
        }
        while (unique.size() > 1 && same(unique.get(0), unique.get(unique.size() - 1))) {
            unique.remove(unique.size() - 1);
        }
        if (unique.size() < 3) {
            return;
        }
        double[] normal = newellNormal(unique);
        if (normal == null) {
            return;
        }
        int first = positions.size();
        for (double[] corner : unique) {
            positions.add(corner);
            normals.add(normal);
        }
        for (int k = 1; k < unique.size() - 1; k++) {
            indices.add(first);
            indices.add(first + k);
            indices.add(first + k + 1);
        }
    }

    Mesh toMesh() {
        float[] p = new float[positions.size() * 3];
        float[] n = new float[normals.size() * 3];
        for (int v = 0; v < positions.size(); v++) {
            for (int k = 0; k < 3; k++) {
                p[v * 3 + k] = (float) positions.get(v)[k];
                n[v * 3 + k] = (float) normals.get(v)[k];
            }
        }
        int[] ix = new int[indices.size()];
        for (int i = 0; i < ix.length; i++) {
            ix[i] = indices.get(i);
        }
        return new Mesh(p, n, ix);
    }

    private static boolean same(double[] a, double[] b) {
        double dx = a[0] - b[0];
        double dy = a[1] - b[1];
        double dz = a[2] - b[2];
        return dx * dx + dy * dy + dz * dz < MERGE_DISTANCE * MERGE_DISTANCE;
    }

    /** Unit normal following the counter-clockwise winding, or null if the face has no area. */
    private static double[] newellNormal(List<double[]> corners) {
        double nx = 0;
        double ny = 0;
        double nz = 0;
        for (int i = 0; i < corners.size(); i++) {
            double[] a = corners.get(i);
            double[] b = corners.get((i + 1) % corners.size());
            nx += (a[1] - b[1]) * (a[2] + b[2]);
            ny += (a[2] - b[2]) * (a[0] + b[0]);
            nz += (a[0] - b[0]) * (a[1] + b[1]);
        }
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1e-12) {
            return null;
        }
        return new double[] {nx / length, ny / length, nz / length};
    }
}
