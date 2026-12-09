package quick.blockout.solid;

import java.util.Objects;

import eu.mihosoft.jcsg.CSG;

/**
 * Everything inside {@code left} but not inside {@code right}. The faces the cut leaves
 * come from {@code right}, so they have its color.
 */
public final class Subtract extends Solid {

    private final Solid left;
    private final Solid right;

    public Subtract(Solid left, Solid right) {
        this.left = Objects.requireNonNull(left, "left");
        this.right = Objects.requireNonNull(right, "right");
    }

    public Solid left() {
        return left;
    }

    public Solid right() {
        return right;
    }

    @Override
    CSG toCsg() {
        return left.toCsg().difference(right.toCsg());
    }

    @Override
    public Subtract copy() {
        return new Subtract(left.copy(), right.copy());
    }

    @Override
    public String toString() {
        return "Subtract[" + left + ", " + right + "]";
    }
}
