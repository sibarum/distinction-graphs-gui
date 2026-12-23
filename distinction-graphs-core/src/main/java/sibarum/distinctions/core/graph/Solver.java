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
import java.util.function.Function;

/**
 * Reads a graph: from the values given, every value the three moves reach ({@code Core.lean}), each with its reason.
 *
 * <p>A move counts only if its answer is settled. Closing and completing always are, so they go first, in rounds: a
 * round uses only what the rounds before it found, so a value is found by a shortest route. Opening settles the pair and
 * not which side is which, so it is last, and both ways round are tried: the one the person prefers is shown unless
 * only the other fits the rest of the graph. A pair that holds both ways is a choice, and whatever changes with it is
 * said to vary.
 *
 * <p>What is open after all of that may still be settled by a loop as a whole, so the loops are followed last
 * ({@link Loops}), and what they say goes round again.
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
        return new Solution(way.found, way.clashes, way.beyond, way.choices, way.forced, way.varying, way.loops, solver.whole);
    }

    /** One way round for the pairs opened so far, and what follows. */
    private static final class Way {
        final Map<Integer, Finding> found = new LinkedHashMap<>();
        final List<Clash> clashes = new ArrayList<>();
        final Set<Integer> beyond = new LinkedHashSet<>();
        final Set<Integer> choices = new HashSet<>();
        final Set<Integer> forced = new HashSet<>();
        final Set<Integer> varying = new HashSet<>();
        final List<Solution.Loop> loops = new ArrayList<>();
        int round;

        Way copy() {
            Way w = new Way();
            w.found.putAll(found);
            w.beyond.addAll(beyond);
            w.loops.addAll(loops);
            w.round = round;
            return w;
        }

        /** The closings no value fits, which are left out of what follows. */
        Set<Loops.Closing> aside() {
            Set<Loops.Closing> out = new HashSet<>();
            loops.stream().filter(l -> !l.fits()).forEach(l -> out.add(new Loops.Closing(l.distinction(), l.op())));
            return out;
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
                return pair[0].equals(pair[1]) ? settle(open(way.copy(), d, pair[0], pair[1]))
                        : either(d.id(), turned -> open(way.copy(), d, pair[turned ? 1 : 0], pair[turned ? 0 : 1]));
            }
        }
        Loops.Outcome o = Loops.follow(graph, way.found, way.aside());
        if (o.loop() != null) {
            way.loops.add(o.loop());
        }
        return switch (o.kind()) {
            case NONE_FITS -> settle(way);
            case ALWAYS, ONE_FITS -> settle(looped(way.copy(), o, 0));
            case TWO_FIT -> either(o.distinction(), turned -> looped(way.copy(), o, turned ? 1 : 0));
            case NOTHING -> {
                way.beyond.addAll(o.beyond());
                check(way);
                yield way;
            }
        };
    }

    /** Try what opened at {@code distinction} the way preferred, then the other; keep the first unless only the other fits. */
    private Way either(int distinction, Function<Boolean, Way> opened) {
        boolean turned = exchanged.contains(distinction);
        Way first = settle(opened.apply(turned));
        if (ways-- <= 0) {
            whole = false;
            return first;
        }
        Way other = settle(opened.apply(!turned));
        if (first.clashes.size() != other.clashes.size()) {
            Way fits = first.clashes.size() < other.clashes.size() ? first : other;
            fits.forced.add(distinction);
            return fits;
        }
        first.choices.add(distinction);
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
                } else if (total == null && op == Op.TIMES && (a != null && a.isZero() || b != null && b.isZero())) {
                    // {0, ?} closes to 0 whatever ? is.
                    find(way, fresh, c, Optional.of(Value.ZERO), Move.CLOSE, d, op, List.of(a != null ? d.a() : d.b()));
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
            pair = pair(s, p);
        }
        if (pair.isEmpty()) {
            way.beyond.add(d.id());
            return null;
        }
        return pair.get();
    }

    /** The pair that adds to {@code sum} and multiplies to {@code product}: both are roots of t² - st + p. */
    static Optional<Value[]> pair(Value sum, Value product) {
        return sum.times(sum).flatMap(q -> product.times(Value.of(4)).flatMap(q::minus)).flatMap(Value::root)
                .flatMap(r -> sum.plus(r).flatMap(more -> sum.minus(r)
                        .map(less -> new Value[] {half(more), half(less)})));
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

    /** The place a loop was followed from, or one that does not depend on it, with the {@code nth} value that fits. */
    private static Way looped(Way way, Loops.Outcome o, int nth) {
        way.round++;
        way.found.put(o.place(), new Finding(o.values().get(nth), o.kind() == Loops.Kind.TWO_FIT ? Move.OPEN : Move.LOOP,
                o.distinction(), Optional.empty(), o.from(), way.round));
        return way;
    }

    // ------------------------------------------------------------------ whether it all holds

    private void check(Way way) {
        way.loops.stream().filter(l -> !l.fits()).forEach(l -> way.clashes.add(
                new Clash(l.distinction(), l.op(), Optional.empty(), Optional.empty())));
        Set<Loops.Closing> aside = way.aside();
        for (Distinction d : graph.distinctions()) {
            for (Op op : Op.values()) {
                Value wanted = way.at(d.closing(op));
                if (wanted == null || aside.contains(new Loops.Closing(d.id(), op))) {
                    continue;
                }
                Value a = way.at(d.a());
                Value b = way.at(d.b());
                if (a != null && b != null) {
                    Optional<Value> got = op.join(a, b);
                    if (got.isEmpty()) {
                        way.beyond.add(d.id());
                    } else if (!got.get().equals(wanted)) {
                        way.clashes.add(new Clash(d.id(), op, got, Optional.of(wanted)));
                    }
                } else if (op == Op.TIMES && !wanted.isZero() && (a != null && a.isZero() || b != null && b.isZero())) {
                    way.clashes.add(new Clash(d.id(), op, Optional.empty(), Optional.of(wanted)));
                }
            }
        }
    }
}
