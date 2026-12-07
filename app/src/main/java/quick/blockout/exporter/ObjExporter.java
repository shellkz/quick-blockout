package quick.blockout.exporter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import quick.blockout.mesh.Mesh;

/**
 * Writes a Wavefront OBJ file, for quick checks in Blender or other 3D tools.
 * Y is up and triangles are counter-clockwise, which OBJ importers expect.
 */
public final class ObjExporter implements Exporter {

    @Override
    public void export(Mesh mesh, Path out) throws IOException {
        Path parent = out.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        float[] positions = mesh.positions();
        float[] normals = mesh.normals();
        int[] indices = mesh.indices();

        try (BufferedWriter writer = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            writer.write("# quick-blockout: " + mesh.vertexCount() + " vertices, "
                    + mesh.triangleCount() + " triangles\n");
            for (int i = 0; i < positions.length; i += 3) {
                writer.write(line("v", positions, i));
            }
            for (int i = 0; i < normals.length; i += 3) {
                writer.write(line("vn", normals, i));
            }
            // OBJ indices start at 1; "a//a" means position a with normal a, no texture coordinate.
            for (int t = 0; t < indices.length; t += 3) {
                int a = indices[t] + 1;
                int b = indices[t + 1] + 1;
                int c = indices[t + 2] + 1;
                writer.write("f " + a + "//" + a + " " + b + "//" + b + " " + c + "//" + c + "\n");
            }
        }
    }

    /** Always uses '.' as the decimal separator, whatever the system locale. */
    private static String line(String tag, float[] values, int i) {
        return String.format(Locale.ROOT, "%s %.6f %.6f %.6f\n", tag, values[i], values[i + 1], values[i + 2]);
    }
}
