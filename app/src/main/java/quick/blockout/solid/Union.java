package quick.blockout.solid;

import eu.mihosoft.jcsg.CSG;
import java.util.Objects;

/** Everything inside {@code left} or {@code right}. */
public final class Union extends Solid {

    private final Solid left;
    private final Solid right;

    public Union(Solid left, Solid right) {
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
        return left.toCsg().union(right.toCsg());
    }

    @Override
    public Union copy() {
        return new Union(left.copy(), right.copy());
    }

    @Override
    public String toString() {
        return "Union[" + left + ", " + right + "]";
    }
}
