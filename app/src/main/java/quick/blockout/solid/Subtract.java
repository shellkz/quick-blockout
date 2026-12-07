package quick.blockout.solid;

import java.util.Objects;

/** {@code left} with {@code right} cut away. Stores the subtrees only; computes nothing. */
public record Subtract(Solid left, Solid right) implements Solid {

    public Subtract {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
    }
}
