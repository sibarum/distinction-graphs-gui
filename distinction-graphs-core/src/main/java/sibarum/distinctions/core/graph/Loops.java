package sibarum.distinctions.core.graph;

import sibarum.distinctions.core.graph.Solution.Loop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a graph says that no single move reaches. One open place is called {@code x}, and closing and completing carry it
 * on, so that other places are known <i>in terms of</i> it. Where it comes round to a place that is known already, the
 * two have to be the same, and that says what {@code x} is:
 *
 * <ul>
 * <li>{@code c·x² + n·x + k = 0} fits two values, one, or none. {@code [c, n, k]} is the loop's code ({@link Loop}). With
 *     none, whatever {@code x} is the loop does not come back to it.</li>
 * <li>A place can come to the same value whatever {@code x} is, as {@code (x + 1) - x} does, and then that is its value
 *     though {@code x} is open.</li>
 * </ul>
 *
 * <p>Nothing is divided by what could be 0: a pair is completed by × only when its known side is not 0, or its closing is
 * a value and not 0, so that neither side can be. So nothing that would fit is lost on the way.
 *
 * <p>It follows one unknown. What needs two at once ({@code x + y = x·y}) is left open.
 */
final class Loops {

    /** Beyond this power a place is not followed further. */
    private static final int POWER = 6;

    /** What was found, the surest first. */
    enum Kind { NONE_FITS, ALWAYS, ONE_FITS, TWO_FIT, NOTHING }

    /**
     * @param place  the place with a value: the unknown, or, for {@code ALWAYS}, one that does not depend on it
     * @param loop   the loop followed; null for {@code ALWAYS} and {@code NOTHING}
     * @param values what fits, the one preferred first
     * @param from   the places with values that it was read from
     * @param beyond distinctions where a loop came round and this reading cannot say what fits; only with {@code NOTHING}
     */
    record Outcome(Kind kind, int place, int distinction, Op op, Loop loop, List<Value> values, List<Integer> from,
                   Set<Integer> beyond) {
    }

    /** A closing of a distinction. */
    record Closing(int distinction, Op op) {
    }

    /** What a place is in terms of the unknown, where that was read, and the places with values it was read from. */
    private record Known(Ratio ratio, int distinction, Op op, Set<Integer> from) {
    }

    private final Graph graph;
    private final Map<Integer, Finding> found;
    private final Set<Closing> aside;
    private final Set<Integer> beyond = new LinkedHashSet<>();
    private Outcome best;

    private Loops(Graph graph, Map<Integer, Finding> found, Set<Closing> aside) {
        this.graph = graph;
        this.found = found;
        this.aside = aside;
    }

    /** The surest thing any loop says, the closings in {@code aside} left out. */
    static Outcome follow(Graph graph, Map<Integer, Finding> found, Set<Closing> aside) {
        Loops l = new Loops(graph, found, aside);
        for (Place p : graph.places()) {
            if (!found.containsKey(p.id()) && (l.best == null || l.best.kind() != Kind.NONE_FITS)) {
                l.from(p.id());
            }
        }
        return l.best != null ? l.best
                : new Outcome(Kind.NOTHING, -1, -1, null, null, List.of(), List.of(), l.beyond);
    }

    private void offer(Outcome o) {
        if (best == null || o.kind().compareTo(best.kind()) < 0) {
            best = o;
        }
    }

    // ------------------------------------------------------------------ carrying the unknown on

    private void from(int unknown) {
        Map<Integer, Known> known = new LinkedHashMap<>();
        found.forEach((p, f) -> known.put(p, new Known(Ratio.of(f.value()), -1, null, Set.of(p))));
        known.put(unknown, new Known(Ratio.X, -1, null, Set.of()));
        boolean more = true;
        while (more) {
            more = false;
            for (Distinction d : graph.distinctions()) {
                for (Op op : Op.values()) {
                    if (d.closing(op).isPresent() && !aside.contains(new Closing(d.id(), op))) {
                        more |= carry(known, d, op, d.closing(op).getAsInt());
                    }
                }
            }
        }
        for (Distinction d : graph.distinctions()) {
            for (Op op : Op.values()) {
                if (d.closing(op).isPresent() && !aside.contains(new Closing(d.id(), op))) {
                    meet(known, unknown, d, op, d.closing(op).getAsInt());
                }
            }
        }
        known.forEach((p, k) -> {
            if (!found.containsKey(p)) {
                k.ratio().constant().ifPresent(v -> offer(new Outcome(Kind.ALWAYS, p, k.distinction(), k.op(), null,
                        List.of(v), List.copyOf(k.from()), Set.of())));
            }
        });
    }

    /** One place more from this closing, if there is one to be had. */
    private boolean carry(Map<Integer, Known> known, Distinction d, Op op, int closing) {
        Known a = known.get(d.a());
        Known b = known.get(d.b());
        Known total = known.get(closing);
        try {
            if (total == null) {
                return a != null && b != null && put(known, closing, joined(a, b, op), d, op, a, b);
            }
            if (d.equalSides()) {
                return a == null && op == Op.PLUS
                        && put(known, d.a(), total.ratio().over(Ratio.of(Value.of(2))), d, op, total, total);
            }
            if ((a == null) == (b == null)) {
                return false;
            }
            Known side = a == null ? b : a;
            if (op == Op.TIMES && !divides(side, total)) {
                return false;
            }
            return put(known, a == null ? d.a() : d.b(), op == Op.PLUS ? total.ratio().minus(side.ratio())
                    : total.ratio().over(side.ratio()), d, op, total, side);
        } catch (Ratio.Beyond e) {
            return false;
        }
    }

    private static Ratio joined(Known a, Known b, Op op) {
        return op == Op.PLUS ? a.ratio().plus(b.ratio()) : a.ratio().times(b.ratio());
    }

    /** Whether {@code side} cannot be 0: it is a value that is not, or the pair closes to one that is not. */
    private static boolean divides(Known side, Known total) {
        Optional<Value> s = side.ratio().constant();
        return s.isPresent() ? !s.get().isZero() : total.ratio().constant().filter(t -> !t.isZero()).isPresent();
    }

    private static boolean put(Map<Integer, Known> known, int place, Ratio r, Distinction d, Op op, Known x, Known y) {
        if (r.degree() > POWER) {
            return false;
        }
        known.put(place, new Known(r, d.id(), op, both(x.from(), y.from())));
        return true;
    }

    private static Set<Integer> both(Set<Integer> x, Set<Integer> y) {
        Set<Integer> out = new LinkedHashSet<>(x);
        out.addAll(y);
        return out;
    }

    // ------------------------------------------------------------------ coming round

    /** Where all of a closing is known, its sides have to close to it. */
    private void meet(Map<Integer, Known> known, int unknown, Distinction d, Op op, int closing) {
        Known a = known.get(d.a());
        Known b = known.get(d.b());
        Known total = known.get(closing);
        if (a == null || b == null || total == null || nothingUnknown(d, op, closing)) {
            return;
        }
        try {
            Ratio got = joined(a, b, op);
            List<Value> code = total.ratio().against(got);
            if (code.isEmpty()) {
                return;
            }
            if (code.size() > 3) {
                beyond.add(d.id());
                return;
            }
            Value k = code.get(0);
            Value n = code.size() > 1 ? code.get(1) : Value.ZERO;
            Value c = code.size() > 2 ? code.get(2) : Value.ZERO;
            Optional<List<Value>> roots = roots(c, n, k);
            if (roots.isEmpty()) {
                beyond.add(d.id());
                return;
            }
            // What would make a side 0 that cannot be does not fit.
            List<Value> fit = roots.get().stream()
                    .filter(v -> known.values().stream().noneMatch(x -> x.ratio().brokenAt(v))).toList();
            Kind kind = fit.isEmpty() ? Kind.NONE_FITS : fit.size() == 1 ? Kind.ONE_FITS : Kind.TWO_FIT;
            Loop loop = new Loop(unknown, d.id(), op, List.of(c, n, k), !fit.isEmpty(),
                    got.minus(total.ratio()).constant());
            offer(new Outcome(kind, unknown, d.id(), op, loop, fit,
                    List.copyOf(both(both(a.from(), b.from()), total.from())), Set.of()));
        } catch (Ratio.Beyond e) {
            beyond.add(d.id());
        }
    }

    /** Whether this closing says nothing of the unknown: it is all values, or {@code {0, ?}} against a value. */
    private boolean nothingUnknown(Distinction d, Op op, int closing) {
        return found.containsKey(closing) && (found.containsKey(d.a()) && found.containsKey(d.b())
                || op == Op.TIMES && (nothing(d.a()) || nothing(d.b())));
    }

    private boolean nothing(int place) {
        return found.containsKey(place) && found.get(place).value().isZero();
    }

    /** What makes {@code c·x² + n·x + k} be 0, or empty when that cannot be written here. */
    private static Optional<List<Value>> roots(Value c, Value n, Value k) {
        if (c.isZero()) {
            return n.isZero() ? Optional.of(List.of()) : k.negated().over(n).map(List::of);
        }
        return n.negated().over(c).flatMap(sum -> k.over(c).flatMap(product -> Solver.pair(sum, product)))
                .map(p -> p[0].equals(p[1]) ? List.of(p[0]) : new ArrayList<>(List.of(p[0], p[1])));
    }
}
