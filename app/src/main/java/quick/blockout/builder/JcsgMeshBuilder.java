package quick.blockout.builder;

import eu.mihosoft.jcsg.CSG;
import eu.mihosoft.jcsg.Polygon;
import eu.mihosoft.jcsg.PropertyStorage;
import eu.mihosoft.jcsg.Vertex;
import eu.mihosoft.vvecmath.Vector3d;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Primitive;
import quick.blockout.solid.Solid;
import quick.blockout.solid.Subtract;
import quick.blockout.solid.Union;

/**
 * Builds meshes with the JCSG library. This is the only class that uses JCSG:
 * nothing of it leaks into the solid tree or the returned {@link Mesh}.
 *
 * <p>Never call {@code CSG.color()} or {@code CSG.toJavaFXMesh()} here: they need
 * JavaFX, which the project does not ship.
 */
public final class JcsgMeshBuilder implements MeshBuilder {

    /** Property storage key holding a polygon's color as float[] {r, g, b} in 0..1. */
    private static final String COLOR_KEY = "quick-blockout:color";

    /** Polygons whose area is below this are dropped as degenerate. */
    private static final double MIN_NORMAL_LENGTH = 1e-12;

    @Override
    public Mesh build(Solid root) {
        Objects.requireNonNull(root, "root");
        return toMesh(toCsg(root));
    }

    private CSG toCsg(Solid solid) {
        return switch (solid) {
            case Primitive primitive -> fromMesh(primitive.toMesh());
            case Union union -> toCsg(union.left()).union(toCsg(union.right()));
            case Subtract subtract -> toCsg(subtract.left()).difference(toCsg(subtract.right()));
        };
    }

    /**
     * Each triangle of the mesh becomes one JCSG polygon. Its color (the first vertex's)
     * goes in the polygon's property storage under our own key, which JCSG carries
     * through every split; JCSG's own color property is JavaFX-based and not used.
     */
    private static CSG fromMesh(Mesh mesh) {
        float[] p = mesh.positions();
        float[] n = mesh.normals();
        float[] c = mesh.colors();
        int[] indices = mesh.indices();
        List<Polygon> polygons = new ArrayList<>(mesh.triangleCount());
        for (int t = 0; t < indices.length; t += 3) {
            List<Vertex> vertices = new ArrayList<>(3);
            for (int k = 0; k < 3; k++) {
                int i = indices[t + k] * 3;
                vertices.add(new Vertex(
                        Vector3d.xyz(p[i], p[i + 1], p[i + 2]),
                        Vector3d.xyz(n[i], n[i + 1], n[i + 2])));
            }
            int first = indices[t] * 3;
            PropertyStorage storage = new PropertyStorage();
            storage.set(COLOR_KEY, new float[] {c[first], c[first + 1], c[first + 2]});
            polygons.add(new Polygon(vertices, storage));
        }
        return CSG.fromPolygons(polygons);
    }

    private static float[] colorOf(Polygon polygon) {
        return polygon.getStorage().<float[]>getValue(COLOR_KEY).orElse(Mesh.DEFAULT_COLOR);
    }

    /**
     * Fan-triangulates JCSG's convex polygons. Every polygon gets its own vertices
     * and a flat normal, so faces stay sharp.
     */
    private static Mesh toMesh(CSG csg) {
        List<Polygon> polygons = csg.getPolygons();
        double[][] faceNormals = new double[polygons.size()][];
        int vertexCount = 0;
        int triangleCount = 0;
        for (int f = 0; f < polygons.size(); f++) {
            List<Vertex> vertices = polygons.get(f).vertices;
            if (vertices.size() < 3) {
                continue;
            }
            double[] normal = newellNormal(vertices);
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
                vertex++;
            }
            for (int k = 1; k < vertices.size() - 1; k++) {
                indices[index++] = first;
                indices[index++] = first + k;
                indices[index++] = first + k + 1;
            }
        }
        return new Mesh(positions, normals, colors, indices);
    }

    /**
     * Unit normal of a polygon by Newell's method, following its counter-clockwise
     * winding; {@code null} if the polygon has no area.
     */
    private static double[] newellNormal(List<Vertex> vertices) {
        double nx = 0;
        double ny = 0;
        double nz = 0;
        for (int i = 0; i < vertices.size(); i++) {
            Vector3d a = vertices.get(i).pos;
            Vector3d b = vertices.get((i + 1) % vertices.size()).pos;
            nx += (a.getY() - b.getY()) * (a.getZ() + b.getZ());
            ny += (a.getZ() - b.getZ()) * (a.getX() + b.getX());
            nz += (a.getX() - b.getX()) * (a.getY() + b.getY());
        }
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < MIN_NORMAL_LENGTH) {
            return null;
        }
        return new double[] {nx / length, ny / length, nz / length};
    }
}
