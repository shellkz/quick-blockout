package quick.blockout.solid;

import java.util.Objects;

/** Everything inside {@code left} or {@code right}. Stores the subtrees only; computes nothing. */
public record Union(Solid left, Solid right) implements Solid {

    public Union {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
    }
}
