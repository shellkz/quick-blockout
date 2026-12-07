package quick.blockout;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import quick.blockout.builder.JcsgMeshBuilder;
import quick.blockout.builder.MeshBuilder;
import quick.blockout.exporter.EdgeOutline;
import quick.blockout.exporter.Exporter;
import quick.blockout.exporter.GradientAxis;
import quick.blockout.exporter.ObjExporter;
import quick.blockout.exporter.SpriteExporter;
import quick.blockout.exporter.ViewAngle;
import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Axis;
import quick.blockout.solid.Box;
import quick.blockout.solid.Cylinder;
import quick.blockout.solid.Frustum;
import quick.blockout.solid.Solid;

public class App {

    public static void main(String[] args) throws IOException {
        Path outDir = Path.of(args.length > 0 ? args[0] : "out");
        MeshBuilder builder = new JcsgMeshBuilder();
        Exporter exporter = new ObjExporter();

        Solid arch = buildArch();
        Mesh archMesh = builder.build(arch);
        exporter.export(archMesh, outDir.resolve("arch.obj"));
        System.out.println("arch:  " + archMesh);

        Solid chair = buildChair();
        Mesh chairMesh = builder.build(chair);
        exporter.export(chairMesh, outDir.resolve("chair.obj"));
        System.out.println("chair: " + chairMesh);

        // 64 x 64, looking down 60 degrees, from 8 directions.
        spriteExporter(64, eightDirections(60)).export(chairMesh, outDir.resolve("chair_sprites"));

        Solid car = buildCar();
        Mesh carMesh = builder.build(car);
        exporter.export(carMesh, outDir.resolve("car.obj"));
        // Larger and lower than the chair, so the long, low car and its wheels show.
        spriteExporter(128, eightDirections(30)).export(carMesh, outDir.resolve("car_sprites"));
        System.out.println("car:   " + carMesh);

        System.out.println("written to " + outDir.toAbsolutePath());
    }

    /** 8 directions around the model, every 45 degrees, all looking down {@code pitch} degrees. */
    static List<ViewAngle> eightDirections(double pitch) {
        List<ViewAngle> angles = new ArrayList<>();
        for (int yaw = 0; yaw < 360; yaw += 45) {
            angles.add(new ViewAngle(yaw, pitch));
        }
        return angles;
    }

    /** The shared sprite look; only size and angles differ per model. */
    static SpriteExporter spriteExporter(int size, List<ViewAngle> angles) {
        Color shadow = new Color(40, 45, 60);
        return new SpriteExporter(size, angles)
                .withAxisGradient(GradientAxis.Y, shadow, 0.2, 4)  // darker toward the floor
                //.withAxisGradient(GradientAxis.Z, shadow, 0.2, 1)  // a little darker toward the back
                .withDepthShading(shadow, 0.2,  4)
                .withEdges(new Color(30, 25, 35), 1, 0.7, EdgeOutline.NONE)  // color, thickness, strength, outline
                .withAlphaCutoff(0.5);
    }

    /**
     * A simple sedan standing on y = 0, facing +z, in meters: a body with four wheel
     * arches cut out, a cabin that slopes gently at the windshield and steeply at the
     * rear window, and four wheels lying along x.
     */
    static Solid buildCar() {
        double length = 4.0;                 // along z
        double width = 1.7;                  // along x
        double bodyBottom = 0.25;            // ground clearance
        double bodyHeight = 0.6;
        double wheelRadius = 0.32;
        double wheelWidth = 0.22;
        double wheelBase = 2.5;              // front axle to rear axle
        double wheelInset = 0.02;            // wheel outer face to body side
        double archRadius = 0.38;            // a little larger than the wheel
        double archDepth = 0.4;              // how far the arch cuts in from the side
        double cabinHeight = 0.55;
        double cabinBottomWidth = 1.5;
        double cabinBottomDepth = 2.2;
        double cabinTopWidth = 1.2;
        double cabinTopDepth = 1.2;
        double cabinCenterZ = -0.2;          // cabin sits a little behind the middle
        double cabinTopShiftZ = -0.25;       // roof pushed back: long windshield, steep rear
        double overlap = 0.02;               // so the cabin and body join in the union

        int wheelSegments = 12;
        // A polygon wheel has a flat side at the bottom, which is closer to the axle than
        // the radius (which goes to the corners); set the axle so that side is on y = 0.
        double axleY = wheelRadius * Math.cos(Math.PI / wheelSegments);

        double bodyTop = bodyBottom + bodyHeight;
        Solid car = new Box(width, bodyHeight, length).translated(0, bodyBottom + bodyHeight / 2, 0);

        double wheelX = width / 2 - wheelInset - wheelWidth / 2;
        double archX = width / 2 - archDepth / 2 + 0.05; // pokes out past the side to cut cleanly
        for (int sz : new int[] {-1, 1}) {
            double axleZ = sz * wheelBase / 2;
            for (int sx : new int[] {-1, 1}) {
                car = car.subtract(new Cylinder(archRadius, archDepth + 0.1, 16, Axis.X)
                        .translated(sx * archX, axleY, axleZ));
            }
        }

        Frustum cabin = new Frustum(cabinBottomWidth, cabinBottomDepth, cabinTopWidth, cabinTopDepth,
                cabinHeight)
                .withTopOffset(0, cabinTopShiftZ)
                .translated(0, bodyTop - overlap + cabinHeight / 2, cabinCenterZ);
        car = car.union(cabin);

        for (int sz : new int[] {-1, 1}) {
            for (int sx : new int[] {-1, 1}) {
                car = car.union(new Cylinder(wheelRadius, wheelWidth, wheelSegments, Axis.X)
                        .translated(sx * wheelX, axleY, sz * wheelBase / 2));
            }
        }
        return car;
    }

    /** A wall with a doorway cut out, plus a block on top. */
    static Solid buildArch() {
        Solid wall = new Box(4, 3, 1);
        Solid doorway = new Box(2, 2, 2).translated(0, -0.5, 0);
        Solid cap = new Box(4.4, 0.4, 1.2).translated(0, 1.7, 0);
        return wall.subtract(doorway).union(cap);
    }

    /**
     * A chair standing on y = 0, facing +z, in meters. The back is two posts (the back
     * legs carried up) joined by one rail near the top. Legs and rail sit inset from the
     * seat edges and post faces, so the surfaces step in and out.
     *
     * <p>Sizes are written in design units and scaled by {@code u} to a roughly real
     * size (seat about 0.45 m high); proportions are exaggerated for pixel-art sprites.
     */
    static Solid buildChair() {
        double u = 0.36;                              // meters per design unit
        double seatThickness = 0.25 * u;
        double seatHeight = 1.25 * u;                 // ground to top of seat
        double top = 3 * u;                           // ground to top of back
        double seatWidth = 1.3 * u;                   // along x
        double seatDepth = 1.3 * u;                   // along z
        double legSize = 0.25 * u;
        double legInset = 0.1 * u;                    // from the seat edge to the leg
        double railHeight = 0.5 * u;
        double railThickness = legSize / 2;           // thinner than the posts, so it sits recessed
        double railGap = 0.15 * u;                    // from the top of the posts down to the rail

        double legOffsetX = seatWidth / 2 - legInset - legSize / 2;
        double legOffsetZ = seatDepth / 2 - legInset - legSize / 2;

        Solid chair = new Box(seatWidth, seatThickness, seatDepth)
                .translated(0, seatHeight - seatThickness / 2, 0);

        // Front legs reach a little into the seat so the union joins them.
        double frontLegHeight = seatHeight - seatThickness / 2;
        for (int sx : new int[] {-1, 1}) {
            chair = chair.union(new Box(legSize, frontLegHeight, legSize)
                    .translated(sx * legOffsetX, frontLegHeight / 2, legOffsetZ));
        }

        // Back legs run from the ground to the top and form the posts of the back.
        for (int sx : new int[] {-1, 1}) {
            chair = chair.union(new Box(legSize, top, legSize)
                    .translated(sx * legOffsetX, top / 2, -legOffsetZ));
        }

        // One rail near the top, running from post center to post center and centered
        // on the posts' depth, so it is set in from the posts on every side.
        double railCenter = top - railGap - railHeight / 2;
        return chair.union(new Box(2 * legOffsetX, railHeight, railThickness)
                .translated(0, railCenter, -legOffsetZ));
    }
}
