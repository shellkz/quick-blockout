package quick.blockout.solid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Collects the flat convex faces of a shape. Faces are kept whole, not split into
 * triangles: CSG cuts a whole face into fewer pieces than it would cut its triangles.
 *
 * <p>Repeated corners are merged, so a quad whose top edge has shrunk to a point
 * becomes a triangle; faces left with no area are dropped. CSG cannot handle faces
 * without area, so shapes that taper to an edge or point rely on this.
 */
final class FaceList {

    /** Corners closer than this are treated as one. */
    private static final double MERGE_DISTANCE = 1e-9;

    private final List<List<double[]>> faces = new ArrayList<>();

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
        if (unique.size() < 3 || Csg.newellNormal(unique) == null) {
            return;
        }
        faces.add(Collections.unmodifiableList(unique));
    }

    /** The faces, each a list of corners {x, y, z} counter-clockwise seen from outside. */
    List<List<double[]>> faces() {
        return Collections.unmodifiableList(faces);
    }

    private static boolean same(double[] a, double[] b) {
        double dx = a[0] - b[0];
        double dy = a[1] - b[1];
        double dz = a[2] - b[2];
        return dx * dx + dy * dy + dz * dz < MERGE_DISTANCE * MERGE_DISTANCE;
    }
}
