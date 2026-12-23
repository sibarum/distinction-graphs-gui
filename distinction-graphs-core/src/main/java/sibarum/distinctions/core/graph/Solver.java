package sibarum.distinctions.core.graph;

import sibarum.distinctions.core.graph.Solution.Clash;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Reads a graph: from the values given, every value the three moves reach ({@code Core.lean}), each with its reason.
 *
 * <p>A move counts only if its answer is settled. Closing and completing always are, so they go first, in rounds: a
 * round uses only what the rounds before it found, so a value is found by a shortest route. Opening settles the pair and
 * not which side is which, so it is last, and both ways round are tried: the one the person prefers is shown unless
 * only the other fits the rest of the graph. A pair that holds both ways is a choice, and whatever changes with it is
 * said to vary.
 *
 * <p>A pure function, so it runs in a step and in a test alike.
 */
public final class Solver {

    /** How many ways round are tried in all. Each opened pair doubles them. */
    private static final int WAYS = 256;

    private final Graph graph;
    private final Set<Integer> exchanged;
    private int ways = WAYS;
    private boolean whole = true;

    private Solver(Graph graph, Set<Integer> exchanged) {
        this.graph = graph;
        this.exchanged = exchanged;
    }

    /** {@code graph} read with each opened pair in {@code exchanged} the other way round, where that fits. */
    public static Solution solve(Graph graph, Set<Integer> exchanged) {
        Solver solver = new Solver(graph, exchanged);
        Way start = new Way();
        for (Place p : graph.places()) {
            p.given().ifPresent(v -> start.found.put(p.id(), Finding.given(v)));
        }
        Way way = solver.settle(start);
        return new Solution(way.found, way.clashes, way.beyond, way.choices, way.forced, way.varying, solver.whole);
    }

    /** One way round for the pairs opened so far, and what follows. */
    private static final class Way {
        final Map<Integer, Finding> found = new LinkedHashMap<>();
        final List<Clash> clashes = new ArrayList<>();
        final Set<Integer> beyond = new LinkedHashSet<>();
        final Set<Integer> choices = new HashSet<>();
        final Set<Integer> forced = new HashSet<>();
        final Set<Integer> varying = new HashSet<>();
        int round;

        Way copy() {
            Way w = new Way();
            w.found.putAll(found);
            w.beyond.addAll(beyond);
            w.round = round;
            return w;
        }

        Value at(int place) {
            Finding f = found.get(place);
            return f == null ? null : f.value();
        }

        Value at(OptionalInt place) {
            return place.isPresent() ? at(place.getAsInt()) : null;
        }
    }

    private Way settle(Way way) {
        while (round(way)) {
            // every round finds at least one more place, so this ends
        }
        for (Distinction d : graph.distinctions()) {
            Value[] pair = way.beyond.contains(d.id()) ? null : opened(way, d);
            if (pair != null) {
                return pair[0].equals(pair[1]) ? settle(open(way.copy(), d, pair[0], pair[1])) : either(way, d, pair);
            }
        }
        check(way);
        return way;
    }

    /** Try {@code d}'s pair the way preferred, then the other; keep the first unless only the other fits. */
    private Way either(Way way, Distinction d, Value[] pair) {
        boolean turned = exchanged.contains(d.id());
        Way first = settle(open(way.copy(), d, pair[turned ? 1 : 0], pair[turned ? 0 : 1]));
        if (ways-- <= 0) {
            whole = false;
            return first;
        }
        Way other = settle(open(way.copy(), d, pair[turned ? 0 : 1], pair[turned ? 1 : 0]));
        if (first.clashes.size() != other.clashes.size()) {
            Way fits = first.clashes.size() < other.clashes.size() ? first : other;
            fits.forced.add(d.id());
            return fits;
        }
        first.choices.add(d.id());
        first.varying.addAll(other.varying);
        for (Place p : graph.places()) {
            if (!Objects.equals(first.at(p.id()), other.at(p.id()))) {
                first.varying.add(p.id());
            }
        }
        return first;
    }

    // ------------------------------------------------------------------ closing and completing

    /** Every value one more close or complete reaches, from what was found before this round; whether there was one. */
    private boolean round(Way way) {
        Map<Integer, Finding> fresh = new LinkedHashMap<>();
        for (Distinction d : graph.distinctions()) {
            for (Op op : Op.values()) {
                OptionalInt closing = d.closing(op);
                if (closing.isEmpty()) {
                    continue;
                }
                int c = closing.getAsInt();
                Value total = way.at(c);
                Value a = way.at(d.a());
                Value b = way.at(d.b());
                if (total == null && a != null && b != null) {
                    find(way, fresh, c, op.join(a, b), Move.CLOSE, d, op, List.of(d.a(), d.b()));
                } else if (total != null && d.equalSides() && a == null && op == Op.PLUS) {
                    // A branch holds both sides equal, so each is half of what they add to.
                    find(way, fresh, d.a(), total.over(Value.of(2)), Move.COMPLETE, d, op, List.of(c));
                } else if (total != null && !d.equalSides() && (a == null) != (b == null)) {
                    Value side = a == null ? b : a;
                    if (op == Op.TIMES && side.isZero()) {
                        continue;   // {0, ?} closing to 0 leaves ? open, and closing to anything else is a clash
                    }
                    find(way, fresh, a == null ? d.a() : d.b(), op.complete(total, side), Move.COMPLETE, d, op,
                            List.of(c, a == null ? d.b() : d.a()));
                }
            }
        }
        way.round++;
        way.found.putAll(fresh);
        return !fresh.isEmpty();
    }

    private static void find(Way way, Map<Integer, Finding> fresh, int place, Optional<Value> value, Move move,
                             Distinction d, Op op, List<Integer> from) {
        if (value.isEmpty()) {
            way.beyond.add(d.id());
        } else {
            fresh.putIfAbsent(place,
                    new Finding(value.get(), move, d.id(), Optional.of(op), from, way.round + 1));
        }
    }

    // ------------------------------------------------------------------ opening

    /** The two sides {@code d} opens into, when its closings are known and neither side is; null when it does not open. */
    private Value[] opened(Way way, Distinction d) {
        Value p = way.at(d.product());
        if (p == null || way.at(d.a()) != null || way.at(d.b()) != null) {
            return null;
        }
        Optional<Value[]> pair;
        if (d.equalSides()) {
            pair = p.root().map(r -> new Value[] {r, r.negated()});
        } else {
            Value s = way.at(d.sum());
            if (s == null) {
                return null;
            }
            // Both sides are roots of t² - st + p.
            pair = s.times(s).flatMap(q -> p.times(Value.of(4)).flatMap(q::minus)).flatMap(Value::root)
                    .flatMap(r -> s.plus(r).flatMap(more -> s.minus(r)
                            .map(less -> new Value[] {half(more), half(less)})));
        }
        if (pair.isEmpty()) {
            way.beyond.add(d.id());
            return null;
        }
        return pair.get();
    }

    private static Value half(Value v) {
        return v.over(Value.of(2)).orElseThrow();
    }

    private static Way open(Way way, Distinction d, Value a, Value b) {
        List<Integer> from = new ArrayList<>();
        d.product().ifPresent(from::add);
        if (!d.equalSides()) {
            d.sum().ifPresent(from::add);
        }
        way.round++;
        way.found.put(d.a(), new Finding(a, Move.OPEN, d.id(), Optional.empty(), from, way.round));
        if (!d.equalSides()) {
            way.found.put(d.b(), new Finding(b, Move.OPEN, d.id(), Optional.empty(), from, way.round));
        }
        return way;
    }

    // ------------------------------------------------------------------ whether it all holds

    private void check(Way way) {
        for (Distinction d : graph.distinctions()) {
            for (Op op : Op.values()) {
                Value wanted = way.at(d.closing(op));
                if (wanted == null) {
                    continue;
                }
                Value a = way.at(d.a());
                Value b = way.at(d.b());
                if (a != null && b != null) {
                    Optional<Value> got = op.join(a, b);
                    if (got.isEmpty()) {
                        way.beyond.add(d.id());
                    } else if (!got.get().equals(wanted)) {
                        way.clashes.add(new Clash(d.id(), op, got, wanted));
                    }
                } else if (op == Op.TIMES && !wanted.isZero() && (a != null && a.isZero() || b != null && b.isZero())) {
                    way.clashes.add(new Clash(d.id(), op, Optional.empty(), wanted));
                }
            }
        }
    }
}
