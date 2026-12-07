package quick.blockout.solid;

import java.awt.Color;
import quick.blockout.mesh.Mesh;

/**
 * A box whose top can be a different size and shifted: the bottom is centered on the
 * origin at y = -height / 2, the top at y = +height / 2, centered at (topOffsetX,
 * topOffsetZ). Widths are along x, depths along z.
 *
 * <p>Top sizes may be 0: a top depth of 0 gives a triangular prism (a gable roof), a
 * top of 0 x 0 gives a pyramid, and a shifted top gives a slanted, lopsided shape such
 * as a ramp or a car cabin.
 */
public final class Frustum extends Primitive {

    private final double bottomWidth;
    private final double bottomDepth;
    private final double topWidth;
    private final double topDepth;
    private final double height;
    private final double topOffsetX;
    private final double topOffsetZ;

    /** A frustum with its top centered over the bottom. */
    public Frustum(double bottomWidth, double bottomDepth, double topWidth, double topDepth,
            double height) {
        this(bottomWidth, bottomDepth, topWidth, topDepth, height, 0, 0, Transform.IDENTITY);
    }

    public Frustum(double bottomWidth, double bottomDepth, double topWidth, double topDepth,
            double height, double topOffsetX, double topOffsetZ, Transform transform) {
        this(bottomWidth, bottomDepth, topWidth, topDepth, height, topOffsetX, topOffsetZ,
                transform, DEFAULT_COLOR);
    }

    private Frustum(double bottomWidth, double bottomDepth, double topWidth, double topDepth,
            double height, double topOffsetX, double topOffsetZ, Transform transform, Color color) {
        super(transform, color);
        if (!(bottomWidth > 0 && bottomDepth > 0) || !Double.isFinite(bottomWidth)
                || !Double.isFinite(bottomDepth)) {
            throw new IllegalArgumentException("bottom sizes must be positive and finite");
        }
        if (!(topWidth >= 0 && topDepth >= 0) || !Double.isFinite(topWidth)
                || !Double.isFinite(topDepth)) {
            throw new IllegalArgumentException("top sizes must be zero or more and finite");
        }
        if (!(height > 0) || !Double.isFinite(height)) {
            throw new IllegalArgumentException("height must be positive and finite");
        }
        if (!Double.isFinite(topOffsetX) || !Double.isFinite(topOffsetZ)) {
            throw new IllegalArgumentException("top offsets must be finite");
        }
        this.bottomWidth = bottomWidth;
        this.bottomDepth = bottomDepth;
        this.topWidth = topWidth;
        this.topDepth = topDepth;
        this.height = height;
        this.topOffsetX = topOffsetX;
        this.topOffsetZ = topOffsetZ;
    }

    public double bottomWidth() {
        return bottomWidth;
    }

    public double bottomDepth() {
        return bottomDepth;
    }

    public double topWidth() {
        return topWidth;
    }

    public double topDepth() {
        return topDepth;
    }

    public double height() {
        return height;
    }

    public double topOffsetX() {
        return topOffsetX;
    }

    public double topOffsetZ() {
        return topOffsetZ;
    }

    /** A copy with the top shifted by (x, z) from the bottom's center. */
    public Frustum withTopOffset(double x, double z) {
        return new Frustum(bottomWidth, bottomDepth, topWidth, topDepth, height, x, z,
                transform(), color());
    }

    /** A copy of this frustum moved by (dx, dy, dz). */
    @Override
    public Frustum translated(double dx, double dy, double dz) {
        return new Frustum(bottomWidth, bottomDepth, topWidth, topDepth, height,
                topOffsetX, topOffsetZ, transform().translate(dx, dy, dz), color());
    }

    @Override
    public Frustum withColor(Color color) {
        return new Frustum(bottomWidth, bottomDepth, topWidth, topDepth, height,
                topOffsetX, topOffsetZ, transform(), color);
    }

    @Override
    protected Mesh localMesh() {
        double by = -height / 2;
        double ty = height / 2;
        double bw = bottomWidth / 2;
        double bd = bottomDepth / 2;
        double tw = topWidth / 2;
        double td = topDepth / 2;
        double ox = topOffsetX;
        double oz = topOffsetZ;

        // Corners go -x-z, +x-z, +x+z, -x+z, for the bottom (b) and the top (t).
        double[] b0 = {-bw, by, -bd};
        double[] b1 = {bw, by, -bd};
        double[] b2 = {bw, by, bd};
        double[] b3 = {-bw, by, bd};
        double[] t0 = {ox - tw, ty, oz - td};
        double[] t1 = {ox + tw, ty, oz - td};
        double[] t2 = {ox + tw, ty, oz + td};
        double[] t3 = {ox - tw, ty, oz + td};

        FaceList faces = new FaceList();
        faces.add(b0, b1, b2, b3); // bottom, facing -y
        faces.add(t3, t2, t1, t0); // top, facing +y; dropped if it has no area
        faces.add(b3, b2, t2, t3); // front, +z
        faces.add(b1, b0, t0, t1); // back, -z
        faces.add(b2, b1, t1, t2); // right, +x
        faces.add(b0, b3, t3, t0); // left, -x
        return faces.toMesh();
    }

    @Override
    public String toString() {
        return "Frustum[bottom " + bottomWidth + " x " + bottomDepth + ", top " + topWidth + " x "
                + topDepth + " offset (" + topOffsetX + ", " + topOffsetZ + "), h=" + height
                + ", " + transform() + "]";
    }
}
