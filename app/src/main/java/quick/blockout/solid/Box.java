package quick.blockout.solid;

/** An axis-aligned box centered on the origin in local space. */
public final class Box extends Primitive {

    private final double sizeX;
    private final double sizeY;
    private final double sizeZ;

    public Box(double sizeX, double sizeY, double sizeZ) {
        if (!(sizeX > 0 && sizeY > 0 && sizeZ > 0)
                || !Double.isFinite(sizeX) || !Double.isFinite(sizeY) || !Double.isFinite(sizeZ)) {
            throw new IllegalArgumentException("box sizes must be positive and finite");
        }
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
    }

    /**
     * A beam from {@code from} to {@code to}: its length runs between the two points (the
     * end faces are centered on them and square to the line), {@code sizeX} is its width,
     * kept level, and {@code sizeZ} its thickness across the other way.
     */
    public static Box between(double[] from, double[] to, double sizeX, double sizeZ) {
        Box box = new Box(sizeX, length(from, to), sizeZ);
        box.placeAlong(from, to);
        return box;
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

    @Override
    public Box copy() {
        return withStateOf(new Box(sizeX, sizeY, sizeZ));
    }

    @Override
    FaceList localFaces() {
        double[] half = {sizeX / 2, sizeY / 2, sizeZ / 2};
        FaceList faces = new FaceList();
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
                int[][] signs = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
                double[][] corners = new double[4][3];
                for (int c = 0; c < 4; c++) {
                    corners[c][axis] = sign * half[axis];
                    corners[c][u] = signs[c][0] * half[u];
                    corners[c][v] = signs[c][1] * half[v];
                }
                faces.add(corners);
            }
        }
        return faces;
    }

    @Override
    public String toString() {
        return "Box[" + sizeX + " x " + sizeY + " x " + sizeZ + ", " + stateText() + "]";
    }
}
