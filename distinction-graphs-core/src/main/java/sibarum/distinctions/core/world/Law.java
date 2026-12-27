package sibarum.distinctions.core.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * A tile constraint: what the tiles at some nodes must be together. Over one node it is a law of that node, over two of
 * an edge, and over a ring of them of a loop. It has no direction: any of its nodes can be the unknown one.
 *
 * @param over  the nodes it names, each once
 * @param holds whether these tiles, in the order of {@code over}, are allowed
 */
public record Law<N, T>(List<N> over, Predicate<List<T>> holds) {

    public Law {
        over = List.copyOf(over);
        if (over.isEmpty() || over.stream().distinct().count() != over.size()) {
            throw new IllegalArgumentException("a law names one node or more, each once");
        }
    }

    /** One law for every edge of {@code lattice}. {@code allowed} says the same of two tiles either way round. */
    public static <N, T> List<Law<N, T>> beside(Lattice<N> lattice, BiPredicate<T, T> allowed) {
        List<N> nodes = lattice.nodes();
        List<Law<N, T>> out = new ArrayList<>();
        Set<N> done = new HashSet<>();
        for (N n : nodes) {
            done.add(n);
            for (N to : lattice.neighbours(n)) {
                if (!done.contains(to)) {
                    out.add(new Law<>(List.of(n, to), t -> allowed.test(t.get(0), t.get(1))));
                }
            }
        }
        return out;
    }
}
