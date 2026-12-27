package sibarum.distinctions.core.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;

/**
 * What is known of each node: the tiles it could still be. Learning about one node rules tiles out at others, as far as
 * the laws carry it and no further, so <b>how far one can see is never decided anywhere</b>: it stops where too much
 * is unknown.
 *
 * <p>Laws are followed one at a time, so a tile left here may still be impossible for several laws together. What is
 * ruled out is always rightly ruled out. A value: learning gives another.
 */
public final class Known<N, T> {

    private final Map<N, List<Law<N, T>>> laws;
    private final Map<N, List<T>> could;

    private Known(Map<N, List<Law<N, T>>> laws, Map<N, List<T>> could) {
        this.laws = laws;
        this.could = could;
    }

    /** Nothing learned yet: any of {@code kinds} at every node, but for what the laws alone rule out. */
    public static <N, T> Known<N, T> nothing(Lattice<N> lattice, List<T> kinds, List<Law<N, T>> laws) {
        Map<N, List<Law<N, T>>> at = new HashMap<>();
        Map<N, List<T>> could = new LinkedHashMap<>();
        for (N n : lattice.nodes()) {
            at.put(n, new ArrayList<>());
            could.put(n, List.copyOf(kinds));
        }
        laws.forEach(l -> l.over().forEach(n -> at.get(n).add(l)));
        Known<N, T> out = new Known<>(at, could);
        out.follow(new ArrayDeque<>(could.keySet()));
        return out;
    }

    /** What {@code n} could still be. Empty when what was learned cannot all be so. */
    public List<T> at(N n) {
        return could.get(n);
    }

    /** What {@code n} is, when only one thing is left. */
    public Optional<T> settled(N n) {
        return at(n).size() == 1 ? Optional.of(at(n).get(0)) : Optional.empty();
    }

    /** Whether some node has nothing left that it could be. */
    public boolean broken() {
        return could.values().stream().anyMatch(List::isEmpty);
    }

    /** This, having learned that the tile at {@code n} is one that {@code fits}, and all that follows. */
    public Known<N, T> learn(N n, Predicate<T> fits) {
        List<T> left = at(n).stream().filter(fits).toList();
        if (left.size() == at(n).size()) {
            return this;
        }
        Known<N, T> out = new Known<>(laws, new LinkedHashMap<>(could));
        out.could.put(n, left);
        out.follow(new ArrayDeque<>(List.of(n)));
        return out;
    }

    /**
     * A tile for every node that all the laws allow, or empty when there is none. It tries, and goes back where it was
     * wrong, so laws that seldom fit together can take it very long. Not every world is equally likely.
     */
    public Optional<Map<N, T>> fill(Random random) {
        if (broken()) {
            return Optional.empty();
        }
        N next = null;
        for (Map.Entry<N, List<T>> e : could.entrySet()) {
            if (e.getValue().size() > 1 && (next == null || e.getValue().size() < at(next).size())) {
                next = e.getKey();
            }
        }
        if (next == null) {
            Map<N, T> out = new LinkedHashMap<>();
            could.forEach((n, t) -> out.put(n, t.get(0)));
            return Optional.of(out);
        }
        List<T> tries = new ArrayList<>(at(next));
        Collections.shuffle(tries, random);
        for (T t : tries) {
            Optional<Map<N, T>> out = learn(next, t::equals).fill(random);
            if (out.isPresent()) {
                return out;
            }
        }
        return Optional.empty();
    }

    /** Rule out, from the nodes that changed, until nothing more follows. Only while this is being made. */
    private void follow(Deque<N> changed) {
        while (!changed.isEmpty()) {
            N from = changed.poll();
            for (Law<N, T> law : laws.get(from)) {
                for (int i = 0; i < law.over().size(); i++) {
                    N n = law.over().get(i);
                    if (n.equals(from) && law.over().size() > 1) {
                        continue;   // what changed was narrowed already; the others are asked to answer to it
                    }
                    int which = i;
                    List<T> left = at(n).stream().filter(t -> possible(law, which, t, new ArrayList<>())).toList();
                    if (left.size() < at(n).size()) {
                        could.put(n, left);
                        changed.add(n);
                    }
                }
            }
        }
    }

    /** Whether {@code law} can hold with {@code t} at its node {@code which}, the first of them being {@code soFar}. */
    private boolean possible(Law<N, T> law, int which, T t, List<T> soFar) {
        int i = soFar.size();
        if (i == law.over().size()) {
            return law.holds().test(List.copyOf(soFar));
        }
        for (T next : i == which ? List.of(t) : at(law.over().get(i))) {
            soFar.add(next);
            boolean fits = possible(law, which, t, soFar);
            soFar.remove(i);
            if (fits) {
                return true;
            }
        }
        return false;
    }
}
