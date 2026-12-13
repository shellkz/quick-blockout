package quick.blockout;

import java.awt.Color;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import quick.blockout.cli.BuildCommand;
import quick.blockout.cli.Cli;
import quick.blockout.cli.Command;
import quick.blockout.cli.DemoCommand;
import quick.blockout.cli.ExplainCommand;
import quick.blockout.cli.NormalCommand;
import quick.blockout.cli.SpriteStyle;
import quick.blockout.exporter.Exporter;
import quick.blockout.exporter.ObjExporter;
import quick.blockout.exporter.SpriteExporter;
import quick.blockout.exporter.ViewAngle;
import quick.blockout.mesh.Mesh;
import quick.blockout.solid.Box;
import quick.blockout.solid.Cylinder;
import quick.blockout.solid.Frustum;
import quick.blockout.solid.Solid;
import quick.blockout.solid.Sphere;

public class App {

    public static void main(String[] args) {
        List<Command> commands = List.of(new BuildCommand(), new NormalCommand(), new DemoCommand(App::demo));
        // explain describes the others, so it gets them; it comes first in the help.
        List<Command> all = new ArrayList<>();
        all.add(new ExplainCommand(commands));
        all.addAll(commands);
        Cli cli = new Cli(all);
        int code = cli.run(args, System.out, System.err);
        if (code != Cli.OK) {
            System.exit(code);
        }
    }

    /** The built-in example models, as OBJ files and sprites in {@code outDir}. */
    static void demo(Path outDir, PrintStream out) throws IOException {
        Exporter exporter = new ObjExporter();

        Solid arch = buildArch();
        Mesh archMesh = arch.toMesh();
        exporter.export(archMesh, outDir.resolve("arch.obj"));
        out.println("arch:  " + archMesh);

        Solid chair = buildChair();
        Mesh chairMesh = chair.toMesh();
        exporter.export(chairMesh, outDir.resolve("chair.obj"));
        out.println("chair: " + chairMesh);

        // 64 x 64, looking down 60 degrees, from 8 directions.
        spriteExporter(64, eightDirections(60)).export(chairMesh, outDir.resolve("chair_sprites"));

        Solid car = buildCar();
        Mesh carMesh = car.toMesh();
        exporter.export(carMesh, outDir.resolve("car.obj"));
        // Larger and lower than the chair, so the long, low car and its wheels show.
        spriteExporter(128, eightDirections(30)).export(carMesh, outDir.resolve("car_sprites"));
        out.println("car:   " + carMesh);

        Solid cart = buildCart();
        Mesh cartMesh = cart.toMesh();
        exporter.export(cartMesh, outDir.resolve("cart.obj"));
        spriteExporter(64, eightDirections(45)).export(cartMesh, outDir.resolve("cart_sprites"));
        out.println("cart:  " + cartMesh);

        Solid bus = buildBus();
        Mesh busMesh = bus.toMesh();
        exporter.export(busMesh, outDir.resolve("bus.obj"));
        spriteExporter(256, eightDirections(30)).export(busMesh, outDir.resolve("bus_sprites"));
        out.println("bus:   " + busMesh);

        Solid snowman = buildSnowman();
        Mesh snowmanMesh = snowman.toMesh();
        exporter.export(snowmanMesh, outDir.resolve("snowman.obj"));
        // No edge lines: the round body reads better without them.
        spriteExporter(64, eightDirections(30), false).export(snowmanMesh, outDir.resolve("snowman_sprites"));
        out.println("snowman: " + snowmanMesh);

        out.println("written to " + outDir.toAbsolutePath());
    }

    /** 8 directions around the model, every 45 degrees, all looking down {@code pitch} degrees. */
    static List<ViewAngle> eightDirections(double pitch) {
        return SpriteStyle.around(8, pitch);
    }

    /** The shared sprite look; only size and angles differ per model. */
    static SpriteExporter spriteExporter(int size, List<ViewAngle> angles) {
        return spriteExporter(size, angles, true);
    }

    /** The shared sprite look ({@link SpriteStyle}), with or without edge lines. */
    static SpriteExporter spriteExporter(int size, List<ViewAngle> angles, boolean edges) {
        return SpriteStyle.create(size, angles, edges);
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
        double hubRadius = 0.15;
        double hubThickness = 0.04;          // centered on the tire's outer face, so half sticks out

        Color paint = new Color(176, 150, 72);   // dull yellow body and cabin
        Color silver = new Color(190, 192, 200); // hubcaps, and inside the wheel arches (the cutter's color)
        Color tire = new Color(30, 30, 32);

        int wheelSegments = 12;
        // A polygon wheel has a flat side at the bottom, which is closer to the axle than
        // the radius (which goes to the corners); set the axle so that side is on y = 0.
        double axleY = wheelRadius * Math.cos(Math.PI / wheelSegments);

        double bodyTop = bodyBottom + bodyHeight;
        Solid car = new Box(width, bodyHeight, length)
                .translate(0, bodyBottom + bodyHeight / 2, 0)
                .setColor(paint);

        double wheelX = width / 2 - wheelInset - wheelWidth / 2;
        double archX = width / 2 - archDepth / 2 + 0.05; // pokes out past the side to cut cleanly
        for (int sz : new int[] {-1, 1}) {
            double axleZ = sz * wheelBase / 2;
            for (int sx : new int[] {-1, 1}) {
                car = car.subtract(new Cylinder(archRadius, archDepth + 0.1, 16)
                        .setRotation(0, 0, -90)
                        .translate(sx * archX, axleY, axleZ)
                        .setColor(silver));
            }
        }

        Solid cabin = new Frustum(cabinBottomWidth, cabinBottomDepth, cabinTopWidth, cabinTopDepth,
                cabinHeight)
                .setTopOffset(0, cabinTopShiftZ)
                .translate(0, bodyTop - overlap + cabinHeight / 2, cabinCenterZ)
                .setColor(paint);
        car = car.union(cabin);

        for (int sz : new int[] {-1, 1}) {
            for (int sx : new int[] {-1, 1}) {
                car = car.union(new Cylinder(wheelRadius, wheelWidth, wheelSegments)
                        .setRotation(0, 0, -90)
                        .translate(sx * wheelX, axleY, sz * wheelBase / 2)
                        .setColor(tire));
                // Hubcap: a thin disc in the middle of the tire's outer face.
                double hubX = wheelX + wheelWidth / 2;
                car = car.union(new Cylinder(hubRadius, hubThickness, wheelSegments)
                        .setRotation(0, 0, -90)
                        .translate(sx * hubX, axleY, sz * wheelBase / 2)
                        .setColor(silver));
            }
        }
        return car;
    }

    /**
     * A shopping cart standing on y = 0, facing +z (the handle at the back, -z), in meters:
     * a hollow basket that flares out toward the top and whose rim slopes down to the
     * front, on a frame with a lower tray, two back uprights joined by a handle, and four
     * small wheels. The basket is a plain shell, not a wire mesh.
     */
    static Solid buildCart() {
        double basketBottomY = 0.5;
        double basketHeight = 0.5;           // at the back
        double basketFrontHeight = 0.32;     // the rim slopes down to this at the front
        double basketBottomWidth = 0.45;     // along x
        double basketBottomDepth = 0.65;     // along z
        double basketTopWidth = 0.55;
        double basketTopDepth = 0.9;
        double wall = 0.04;
        double trayY = 0.14;                 // center of the lower tray
        double trayThickness = 0.04;
        double tube = 0.03;                  // frame tube size
        double uprightZ = -0.48;             // just behind the basket's back rim
        double handleY = 1.05;
        double handleRadius = 0.02;
        double wheelRadius = 0.06;
        double wheelWidth = 0.03;
        double wheelX = 0.2;
        double wheelZ = 0.35;

        Color plastic = new Color(190, 60, 50);   // red basket and handle
        Color metal = new Color(180, 185, 190);   // frame
        Color tire = new Color(30, 30, 32);

        // Basket: a frustum, hollowed by a smaller one with the same flare, then cut by
        // a slanted wedge so the rim runs from the back's full height down to the front.
        double bw = basketBottomWidth;
        double bd = basketBottomDepth;
        double tw = basketTopWidth;
        double td = basketTopDepth;
        double h = basketHeight;
        Solid cart = new Frustum(bw, bd, tw, td, h)
                .translate(0, basketBottomY + h / 2, 0)
                .setColor(plastic);

        double poke = 0.1; // the hollow pokes out of the top to cut cleanly
        double innerHeight = h - wall + poke;
        double t0 = wall / h;            // where the hollow starts, as a fraction of the height
        double t1 = (h + poke) / h;      // where it ends
        cart = cart.subtract(new Frustum(
                lerp(bw, tw, t0) - 2 * wall, lerp(bd, td, t0) - 2 * wall,
                lerp(bw, tw, t1) - 2 * wall, lerp(bd, td, t1) - 2 * wall,
                innerHeight)
                .translate(0, basketBottomY + wall + innerHeight / 2, 0)
                .setColor(plastic));

        // The wedge: its slanted underside passes through (front rim, frontTop) and
        // (back rim, backTop), with a margin past both ends; a vertical face at the front.
        double margin = 0.1;
        double frontTop = basketBottomY + basketFrontHeight;
        double slope = (h - basketFrontHeight) / td;
        double cutDepth = td + 4 * margin;
        double cutHeight = slope * (td + 2 * margin);
        double cutBottomZ = td / 2 + margin;
        cart = cart.subtract(new Frustum(tw + 0.2, 2 * margin, tw + 0.2, cutDepth, cutHeight)
                .setTopOffset(0, -cutBottomZ)
                .translate(0, frontTop + cutHeight / 2, cutBottomZ)
                .setColor(plastic));

        // Frame: a lower tray, two front posts up to the basket, two back uprights up to
        // the handle.
        double trayTop = trayY + trayThickness / 2;
        double trayBack = uprightZ - tube / 2;           // under the uprights
        double trayFront = wheelZ + wheelRadius;          // over the front wheels
        double trayDepth = trayFront - trayBack;
        double trayCenterZ = (trayFront + trayBack) / 2;
        cart = cart.union(new Box(2 * wheelX + tube, trayThickness, trayDepth)
                .translate(0, trayY, trayCenterZ)
                .setColor(metal));
        double postHeight = basketBottomY - trayTop + 0.01; // reaches into the basket floor
        double uprightHeight = handleY - trayTop;
        for (int sx : new int[] {-1, 1}) {
            cart = cart.union(new Box(tube, postHeight, tube)
                    .translate(sx * wheelX, trayTop + postHeight / 2, bd / 2 - 0.1)
                    .setColor(metal));
            cart = cart.union(new Box(tube, uprightHeight, tube)
                    .translate(sx * wheelX, trayTop + uprightHeight / 2, uprightZ)
                    .setColor(metal));
        }
        cart = cart.union(new Cylinder(handleRadius, 2 * wheelX + 0.15, 8)
                .setRotation(0, 0, -90)
                .translate(0, handleY, uprightZ)
                .setColor(plastic));

        // Wheels touch the underside of the tray; the flat bottom side sits on y = 0.
        int wheelSegments = 8;
        double axleY = wheelRadius * Math.cos(Math.PI / wheelSegments);
        for (int sz : new int[] {-1, 1}) {
            for (int sx : new int[] {-1, 1}) {
                cart = cart.union(new Cylinder(wheelRadius, wheelWidth, wheelSegments)
                        .setRotation(0, 0, -90)
                        .translate(sx * wheelX, axleY, sz * wheelZ)
                        .setColor(tire));
            }
        }
        return cart;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /**
     * A city bus standing on y = 0, facing +z, in meters: a long box body with four wheel
     * arches, a row of side windows and a windshield set into it, a door on the right
     * (+x) side behind the front wheels, a slightly tapered roof cap, and four wheels.
     */
    static Solid buildBus() {
        double length = 10;                  // along z
        double width = 2.5;                  // along x
        double bodyBottom = 0.3;             // ground clearance
        double bodyHeight = 2.8;
        double roofHeight = 0.15;
        double roofInset = 0.15;             // the roof top is this much narrower on each side
        double wheelRadius = 0.5;
        double wheelWidth = 0.3;
        double wheelInset = 0.03;            // wheel outer face to body side
        double frontAxleZ = 2.6;
        double rearAxleZ = -2.8;
        double archRadius = 0.58;
        double archDepth = 0.5;
        double windowBottom = 1.7;           // from the ground
        double windowTop = 2.8;
        double windowRecess = 0.06;          // how deep windows and door are set in
        double windowLength = 1.3;
        double windowGap = 0.2;              // pillar between windows
        int windowCount = 5;
        double windowsStartZ = 2.6;          // front edge of the first side window
        double windshieldBottom = 1.4;
        double windshieldMargin = 0.15;      // from the body sides
        double doorWidth = 1.1;
        double doorZ = 3.95;                 // center, between the front wheels and the windshield
        double doorBottom = 0.45;
        double overlap = 0.02;

        Color paint = new Color(70, 120, 180);   // blue body and roof
        Color glass = new Color(40, 50, 70);     // windows, windshield and door (the cutters' color)
        Color arch = new Color(60, 60, 65);      // inside the wheel arches
        Color tire = new Color(30, 30, 32);

        int wheelSegments = 16;
        double axleY = wheelRadius * Math.cos(Math.PI / wheelSegments);
        double bodyTop = bodyBottom + bodyHeight;

        Solid bus = new Box(width, bodyHeight, length)
                .translate(0, bodyBottom + bodyHeight / 2, 0)
                .setColor(paint);
        bus = bus.union(new Frustum(width, length, width - 2 * roofInset, length - 2 * roofInset,
                roofHeight)
                .translate(0, bodyTop - overlap + roofHeight / 2, 0)
                .setColor(paint));

        // Wheel arches.
        double archX = width / 2 - archDepth / 2 + 0.05;
        for (double axleZ : new double[] {frontAxleZ, rearAxleZ}) {
            for (int sx : new int[] {-1, 1}) {
                bus = bus.subtract(new Cylinder(archRadius, archDepth + 0.1, 20)
                        .setRotation(0, 0, -90)
                        .translate(sx * archX, axleY, axleZ)
                        .setColor(arch));
            }
        }

        // Side windows: thin boxes that poke out of both sides and cut in windowRecess.
        double windowHeight = windowTop - windowBottom;
        double windowY = windowBottom + windowHeight / 2;
        double cutX = width / 2 - windowRecess / 2 + 0.05;
        for (int i = 0; i < windowCount; i++) {
            double z = windowsStartZ - windowLength / 2 - i * (windowLength + windowGap);
            for (int sx : new int[] {-1, 1}) {
                bus = bus.subtract(new Box(windowRecess + 0.1, windowHeight, windowLength)
                        .translate(sx * cutX, windowY, z)
                        .setColor(glass));
            }
        }

        // Windshield, set into the front face.
        double windshieldHeight = windowTop - windshieldBottom;
        bus = bus.subtract(new Box(width - 2 * windshieldMargin, windshieldHeight, windowRecess + 0.1)
                .translate(0, windshieldBottom + windshieldHeight / 2,
                        length / 2 - windowRecess / 2 + 0.05)
                .setColor(glass));

        // Door on the right side, from near the bottom up to the window line.
        double doorHeight = windowTop - doorBottom;
        bus = bus.subtract(new Box(windowRecess + 0.1, doorHeight, doorWidth)
                .translate(cutX, doorBottom + doorHeight / 2, doorZ)
                .setColor(glass));

        // Wheels.
        double wheelX = width / 2 - wheelInset - wheelWidth / 2;
        for (double axleZ : new double[] {frontAxleZ, rearAxleZ}) {
            for (int sx : new int[] {-1, 1}) {
                bus = bus.union(new Cylinder(wheelRadius, wheelWidth, wheelSegments)
                        .setRotation(0, 0, -90)
                        .translate(sx * wheelX, axleY, axleZ)
                        .setColor(tire));
            }
        }
        return bus;
    }

    /**
     * A snowman standing on y = 0, facing +z, in meters: a big ball, a smaller head on
     * top, two flat coal eyes and a carrot nose (a cone pointing forward).
     */
    static Solid buildSnowman() {
        double bodyRadius = 0.35;
        double headRadius = 0.22;
        double overlap = 0.06;               // how far the head sinks into the body
        double eyeRadius = 0.03;
        double eyeThickness = 0.04;
        double eyeX = 0.07;                  // from the middle of the face
        double eyeUp = 0.07;                 // above the head's center
        double eyeZ = 0.18;                  // center; half sunk into the faceted head
        double noseRadius = 0.035;
        double noseLength = 0.15;
        double noseBaseZ = 0.15;             // the base sits inside the head

        Color snow = new Color(235, 240, 245);
        Color coal = new Color(30, 30, 35);
        Color carrot = new Color(230, 120, 40);

        // The bottom pole is a point, on y = 0.
        Solid snowman = new Sphere(bodyRadius)
                .translate(0, bodyRadius, 0)
                .setColor(snow);
        double headY = 2 * bodyRadius - overlap + headRadius;
        snowman = snowman.union(new Sphere(headRadius)
                .translate(0, headY, 0)
                .setColor(snow));

        for (int sx : new int[] {-1, 1}) {
            snowman = snowman.union(new Cylinder(eyeRadius, eyeThickness, 8)
                    .setRotation(90, 0, 0)
                    .translate(sx * eyeX, headY + eyeUp, eyeZ)
                    .setColor(coal));
        }

        // A cone along z: the tip (top radius 0) is at the +z end, pointing forward.
        snowman = snowman.union(new Cylinder(noseRadius, 0, noseLength, 8)
                .setRotation(90, 0, 0)
                .translate(0, headY, noseBaseZ + noseLength / 2)
                .setColor(carrot));
        return snowman;
    }

    /** A wall with a doorway cut out, plus a block on top. */
    static Solid buildArch() {
        Solid wall = new Box(4, 3, 1);
        Solid doorway = new Box(2, 2, 2).translate(0, -0.5, 0);
        Solid cap = new Box(4.4, 0.4, 1.2).translate(0, 1.7, 0);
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
                .translate(0, seatHeight - seatThickness / 2, 0);

        // Front legs reach a little into the seat so the union joins them.
        double frontLegHeight = seatHeight - seatThickness / 2;
        for (int sx : new int[] {-1, 1}) {
            chair = chair.union(new Box(legSize, frontLegHeight, legSize)
                    .translate(sx * legOffsetX, frontLegHeight / 2, legOffsetZ));
        }

        // Back legs run from the ground to the top and form the posts of the back.
        for (int sx : new int[] {-1, 1}) {
            chair = chair.union(new Box(legSize, top, legSize)
                    .translate(sx * legOffsetX, top / 2, -legOffsetZ));
        }

        // One rail near the top, running from post center to post center and centered
        // on the posts' depth, so it is set in from the posts on every side.
        double railCenter = top - railGap - railHeight / 2;
        return chair.union(new Box(2 * legOffsetX, railHeight, railThickness)
                .translate(0, railCenter, -legOffsetZ));
    }
}
