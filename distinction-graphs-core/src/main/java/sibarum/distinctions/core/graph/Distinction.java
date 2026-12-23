package sibarum.distinctions.core.graph;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/**
 * One distinction: a pair of sides, closing to {@code sum} by + and to {@code product} by ×. It is a relation
 * ({@code Closes a b s p} in {@code Core.lean}) and has no inputs or outputs: which places are known decides which way it
 * is read. Either closing may be left out, for a pair that is opened one way only.
 *
 * @param a       the place of one side
 * @param b       the place of the other; the same place when a branch holds both sides equal
 * @param sum     the place it closes to by +
 * @param product the place it closes to by ×
 */
public record Distinction(int id, int a, int b, OptionalInt sum, OptionalInt product) {

    public Distinction {
        if (sum.isEmpty() && product.isEmpty()) {
            throw new IllegalArgumentException("a distinction closes at least one way");
        }
    }

    public static Distinction both(int id, int a, int b, int sum, int product) {
        return new Distinction(id, a, b, OptionalInt.of(sum), OptionalInt.of(product));
    }

    public static Distinction plus(int id, int a, int b, int sum) {
        return new Distinction(id, a, b, OptionalInt.of(sum), OptionalInt.empty());
    }

    public static Distinction times(int id, int a, int b, int product) {
        return new Distinction(id, a, b, OptionalInt.empty(), OptionalInt.of(product));
    }

    /** The place this closes to by {@code op}. */
    public OptionalInt closing(Op op) {
        return op == Op.PLUS ? sum : product;
    }

    /** Whether one place is both sides. */
    public boolean equalSides() {
        return a == b;
    }

    /** Every place it names, each once. */
    public Set<Integer> places() {
        Set<Integer> out = new LinkedHashSet<>(List.of(a));
        out.add(b);
        sum.ifPresent(out::add);
        product.ifPresent(out::add);
        return out;
    }
}
