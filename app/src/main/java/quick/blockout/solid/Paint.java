package quick.blockout.solid;

import java.awt.Color;
import java.util.Objects;

import eu.mihosoft.jcsg.CSG;

/**
 * {@code body} with the part inside {@code region} painted {@code color}: windows,
 * lights or stripes on a car body. The shape stays the shape of {@code body}; only the
 * faces of it that lie inside {@code region} change color. {@code region} adds nothing
 * where it sticks out of the body.
 *
 * <p>Made as {@code (body - region) + recolor(body ∩ region)}. The intersection's outer
 * skin comes from {@code body}, so it would keep the body's color without the recolor.
 */
public final class Paint extends Solid {

    private final Solid body;
    private final Solid region;
    private final Color color;

    public Paint(Solid body, Solid region, Color color) {
        this.body = Objects.requireNonNull(body, "body");
        this.region = Objects.requireNonNull(region, "region");
        this.color = Objects.requireNonNull(color, "color");
    }

    public Solid body() {
        return body;
    }

    public Solid region() {
        return region;
    }

    public Color color() {
        return color;
    }

    @Override
    CSG toCsg() {
        CSG b = body.toCsg();
        CSG r = region.toCsg();
        // JCSG's operations copy their inputs, so b and r can be used twice.
        return b.difference(r).union(Csg.recolor(b.intersect(r), color));
    }

    @Override
    public Paint copy() {
        return new Paint(body.copy(), region.copy(), color);
    }

    @Override
    public String toString() {
        return "Paint[" + body + ", " + region + ", color #"
                + String.format("%06x", color.getRGB() & 0xffffff) + "]";
    }
}
