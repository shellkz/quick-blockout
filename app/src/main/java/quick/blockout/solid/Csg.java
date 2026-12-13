package quick.blockout.solid;

import eu.mihosoft.jcsg.CSG;
import eu.mihosoft.jcsg.Polygon;
import eu.mihosoft.jcsg.PropertyStorage;
import eu.mihosoft.jcsg.Vertex;
import eu.mihosoft.vvecmath.Vector3d;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import quick.blockout.mesh.Mesh;

/**
 * The bridge to the JCSG library: shape faces in, a {@link Mesh} out. Only this class
 * and the {@code toCsg()} methods of the solid nodes touch JCSG, and none of it is
 * public.
 *
 * <p>Never call {@code CSG.color()} or {@code CSG.toJavaFXMesh()}: they need the full
 * JavaFX runtime, which the project does not ship (only {@code javafx.scene.paint.Color},
 * which JCSG's {@code PropertyStorage} loads).
 */
final class Csg {

    /** Property storage key holding a polygon's color as float[] {r, g, b} in 0..1. */
    private static final String COLOR_KEY = "quick-blockout:color";

    /** Property storage key holding a polygon's material id as an Integer; absent means none. */
    private static final String MATERIAL_KEY = "quick-blockout:material";

    /** Polygons whose area is below this are dropped as degenerate. */
    private static final double MIN_NORMAL_LENGTH = 1e-12;

    private Csg() {
    }

    /**
     * A shape's faces, placed by {@code transform}, all in {@code color} and of material
     * {@code material} (0 for none). Each face becomes one JCSG polygon, whole: its color
     * and material go in the polygon's property storage
     * under our own key, which JCSG carries through every split.
     */
    static CSG fromFaces(FaceList faces, Transform transform, Color color, int material) {
        float[] rgb = {color.getRed() / 255f, color.getGreen() / 255f, color.getBlue() / 255f};
        List<Polygon> polygons = new ArrayList<>();
        for (List<double[]> face : faces.faces()) {
            List<double[]> corners = new ArrayList<>(face.size());
            for (double[] corner : face) {
                corners.add(transform.apply(corner));
            }
            if (transform.flipsWinding()) {
                Collections.reverse(corners);
            }
            // Scaling can change a face's direction, so take the normal after the transform.
            double[] n = newellNormal(corners);
            if (n == null) {
                continue;
            }
            Vector3d normal = Vector3d.xyz(n[0], n[1], n[2]);
            List<Vertex> vertices = new ArrayList<>(corners.size());
            for (double[] c : corners) {
                vertices.add(new Vertex(Vector3d.xyz(c[0], c[1], c[2]), normal));
            }
            PropertyStorage storage = new PropertyStorage();
            storage.set(MATERIAL_KEY, material);
            storage.set(COLOR_KEY, rgb.clone());
            polygons.add(new Polygon(vertices, storage));
        }
        return CSG.fromPolygons(polygons);
    }

    /**
     * {@code csg} moved by {@code transform}. Colors are kept (the property storage is
     * shared, which is safe: it is never changed after a polygon is made).
     */
    static CSG transformed(CSG csg, Transform transform) {
        if (transform.equals(Transform.IDENTITY)) {
            return csg;
        }
        List<Polygon> polygons = new ArrayList<>();
        for (Polygon polygon : csg.getPolygons()) {
            List<double[]> corners = new ArrayList<>(polygon.vertices.size());
            for (Vertex v : polygon.vertices) {
                corners.add(transform.apply(new double[] {v.pos.getX(), v.pos.getY(), v.pos.getZ()}));
            }
            if (transform.flipsWinding()) {
                Collections.reverse(corners);
            }
            double[] n = newellNormal(corners);
            if (n == null) {
                continue;
            }
            Vector3d normal = Vector3d.xyz(n[0], n[1], n[2]);
            List<Vertex> vertices = new ArrayList<>(corners.size());
            for (double[] c : corners) {
                vertices.add(new Vertex(Vector3d.xyz(c[0], c[1], c[2]), normal));
            }
            polygons.add(new Polygon(vertices, polygon.getStorage()));
        }
        return CSG.fromPolygons(polygons);
    }

    /**
     * {@code csg} with every polygon in {@code color}, and of {@code material} if it is not
     * null (null keeps each polygon's own material). The polygons are rebuilt with
     * their own property storage: split pieces of one face share theirs, and those
     * pieces may also sit in other solids.
     */
    static CSG recolor(CSG csg, Color color, Integer material) {
        float[] rgb = {color.getRed() / 255f, color.getGreen() / 255f, color.getBlue() / 255f};
        List<Polygon> polygons = new ArrayList<>();
        for (Polygon polygon : csg.getPolygons()) {
            List<Vertex> vertices = new ArrayList<>(polygon.vertices.size());
            for (Vertex v : polygon.vertices) {
                vertices.add(v.clone());
            }
            PropertyStorage storage = new PropertyStorage();
            storage.set(COLOR_KEY, rgb.clone());
            storage.set(MATERIAL_KEY, material != null ? material : materialOf(polygon));
            polygons.add(new Polygon(vertices, storage));
        }
        return CSG.fromPolygons(polygons);
    }

    /**
     * Fan-triangulates JCSG's convex polygons. Every polygon gets its own vertices and a
     * flat normal, so faces stay sharp.
     */
    static Mesh toMesh(CSG csg) {
        List<Polygon> polygons = csg.getPolygons();
        double[][] faceNormals = new double[polygons.size()][];
        int vertexCount = 0;
        int triangleCount = 0;
        for (int f = 0; f < polygons.size(); f++) {
            List<Vertex> vertices = polygons.get(f).vertices;
            if (vertices.size() < 3) {
                continue;
            }
            double[] normal = newellNormal(positionsOf(vertices));
            if (normal == null) {
                continue;
            }
            faceNormals[f] = normal;
            vertexCount += vertices.size();
            triangleCount += vertices.size() - 2;
        }

        float[] positions = new float[vertexCount * 3];
        float[] normals = new float[vertexCount * 3];
        float[] colors = new float[vertexCount * 3];
        int[] materials = new int[vertexCount];
        int[] indices = new int[triangleCount * 3];
        int vertex = 0;
        int index = 0;
        for (int f = 0; f < polygons.size(); f++) {
            double[] normal = faceNormals[f];
            if (normal == null) {
                continue;
            }
            Polygon polygon = polygons.get(f);
            float[] color = colorOf(polygon);
            int material = materialOf(polygon);
            List<Vertex> vertices = polygon.vertices;
            int first = vertex;
            for (Vertex v : vertices) {
                int base = vertex * 3;
                positions[base] = (float) v.pos.getX();
                positions[base + 1] = (float) v.pos.getY();
                positions[base + 2] = (float) v.pos.getZ();
                normals[base] = (float) normal[0];
                normals[base + 1] = (float) normal[1];
                normals[base + 2] = (float) normal[2];
                System.arraycopy(color, 0, colors, base, 3);
                materials[vertex] = material;
                vertex++;
            }
            for (int k = 1; k < vertices.size() - 1; k++) {
                indices[index++] = first;
                indices[index++] = first + k;
                indices[index++] = first + k + 1;
            }
        }
        return new Mesh(positions, normals, colors, materials, indices);
    }

    private static float[] colorOf(Polygon polygon) {
        return polygon.getStorage().<float[]>getValue(COLOR_KEY).orElse(Mesh.DEFAULT_COLOR);
    }

    private static int materialOf(Polygon polygon) {
        return polygon.getStorage().<Integer>getValue(MATERIAL_KEY).orElse(Mesh.NO_MATERIAL);
    }

    private static List<double[]> positionsOf(List<Vertex> vertices) {
        List<double[]> points = new ArrayList<>(vertices.size());
        for (Vertex v : vertices) {
            points.add(new double[] {v.pos.getX(), v.pos.getY(), v.pos.getZ()});
        }
        return points;
    }

    /**
     * Unit normal of a polygon by Newell's method, following its counter-clockwise
     * winding; {@code null} if the polygon has no area.
     */
    static double[] newellNormal(List<double[]> corners) {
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
        if (length < MIN_NORMAL_LENGTH) {
            return null;
        }
        return new double[] {nx / length, ny / length, nz / length};
    }
}
