package sibarum.distinctions.core.graph;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * What a graph leaves for a person to turn, worked out from the graph alone: which places can be moved, what follows
 * each, and which pairs can be exchanged.
 *
 * <p>The solver is asked. An open place is held at a value, the graph is read, and whatever has a value now follows it.
 * The place that takes most with it is the first handle, and the same is asked of what is still open. The values are
 * awkward ones and two lots are tried, so that a place is not thought to be settled because the value happened to suit;
 * nothing about them is in the answer.
 *
 * <p>A closing that does not hold has its missing distinction drawn first ({@link Reveal}), so {@code x + 1 = x} leaves
 * {@code x} to turn.
 *
 * @param switches the pairs that hold either way round before anything is held, by distinction
 * @param handles  the places to move, each worked out with those before it held
 * @param unsaid   open places that are no handle and follow none: what they are is beyond this reading
 */
public record Controls(Set<Integer> switches, List<Handle> handles, Set<Integer> unsaid) {

    /**
     * A place that can be moved.
     *
     * @param follow   the places that have a value once this is held
     * @param switches the pairs that then hold either way round, and did not come up before
     * @param steps    the clicks the graph itself gives it; what another handle is held at gives none
     */
    public record Handle(int place, Set<Integer> follow, Set<Integer> switches, List<Step> steps) {

        public Handle {
            follow = Set.copyOf(follow);
            switches = Set.copyOf(switches);
            steps = List.copyOf(steps);
        }
    }

    /**
     * One click of a handle: it is a side of {@code distinction}, whose other side is {@code by}, so closing the pair by
     * {@code op} takes it one step on.
     *
     * @param home  how many steps bring it back to where it was; empty when none do
     * @param faces how many bring it back to the way it faced, for a step by ×; empty when none do, and by +
     */
    public record Step(int distinction, Op op, Value by, OptionalInt home, OptionalInt faces) {

        /** A direction that comes back in one of these values does so by here: twice as far as the longest turn, 6. */
        private static final int TURN = 12;

        static Step of(int distinction, Op op, Value by) {
            if (op == Op.PLUS) {
                return new Step(distinction, op, by, by.isZero() ? OptionalInt.of(1) : OptionalInt.empty(),
                        OptionalInt.empty());
            }
            OptionalInt home = OptionalInt.empty();
            OptionalInt faces = OptionalInt.empty();
            Value at = by;
            for (int n = 1; n <= TURN && !by.isZero(); n++) {
                home = home.isEmpty() && at.equals(Value.ONE) ? OptionalInt.of(n) : home;
                faces = faces.isEmpty() && positive(at) ? OptionalInt.of(n) : faces;
                at = at.times(by).orElseThrow();
            }
            return new Step(distinction, op, by, home, faces);
        }

        /** Whether {@code v} is a real number above 0, from whole numbers alone. */
        private static boolean positive(Value v) {
            if (v.d().signum() <= 0 || v.a().signum() == v.b().signum()) {
                return v.b().signum() == 0 ? v.a().signum() > 0 : v.d().signum() > 0 && v.a().signum() > 0;
            }
            // a and b√d pull opposite ways, or a is 0: the larger decides.
            int larger = v.a().multiply(v.a()).compareTo(v.b().multiply(v.b()).multiply(v.d()));
            return larger > 0 ? v.a().signum() > 0 : v.b().signum() > 0;
        }
    }

    public Controls {
        switches = Set.copyOf(switches);
        handles = List.copyOf(handles);
        unsaid = Set.copyOf(unsaid);
    }

    /** What {@code graph} leaves to turn, with the pairs in {@code exchanged} the other way round. */
    public static Controls of(Graph graph, Set<Integer> exchanged) {
        Set<Integer> asked = new LinkedHashSet<>();
        graph.places().forEach(p -> asked.add(p.id()));
        Graph whole = Reveal.reveal(graph, exchanged).graph();
        Controls a = found(whole, asked, exchanged, 101, 7);
        Controls b = found(whole, asked, exchanged, 1009, 11);
        return b.handles.size() > a.handles.size() ? b : a;
    }

    private static Controls found(Graph graph, Set<Integer> asked, Set<Integer> exchanged, long top, long bottom) {
        Graph g = graph;
        Solution s = Solver.solve(g, exchanged);
        Solution known = s;
        Set<Integer> switches = s.choices();
        List<Handle> handles = new ArrayList<>();
        while (true) {
            Handle best = null;
            Graph held = null;
            Solution then = null;
            // A different one for each handle, so that no two have anything to do with each other.
            Value at = Value.of(top + 2L * handles.size() * (handles.size() + 1), bottom);
            for (int p : asked) {
                if (s.value(p).isPresent()) {
                    continue;
                }
                Graph next = g.with(p, x -> x.giving(Optional.of(at)));
                Solution n = Solver.solve(next, exchanged);
                if (!n.clashes().isEmpty()) {
                    continue;   // it cannot be just anything, so it is not for turning
                }
                Handle h = new Handle(p, more(n.found().keySet(), s.found().keySet(), p, asked),
                        more(n.choices(), s.choices(), -1, n.choices()), steps(g, known, p));
                if (best == null || better(h, best)) {
                    best = h;
                    held = next;
                    then = n;
                }
            }
            if (best == null) {
                Set<Integer> unsaid = new HashSet<>(asked);
                unsaid.removeAll(s.found().keySet());
                return new Controls(switches, handles, unsaid);
            }
            handles.add(best);
            g = held;
            s = then;
        }
    }

    /** What takes more with it is the better handle; then what asks fewer questions; then what steps by itself. */
    private static boolean better(Handle h, Handle than) {
        int follow = Integer.compare(h.follow().size(), than.follow().size());
        int asks = Integer.compare(than.switches().size(), h.switches().size());
        return follow != 0 ? follow > 0 : asks != 0 ? asks > 0 : h.steps().size() > than.steps().size();
    }

    private static Set<Integer> more(Set<Integer> now, Set<Integer> before, int but, Set<Integer> of) {
        Set<Integer> out = new HashSet<>(now);
        out.removeAll(before);
        out.remove(but);
        out.retainAll(of);
        return out;
    }

    /** The clicks of {@code place}, by what {@code s} says before anything is held. */
    private static List<Step> steps(Graph g, Solution s, int place) {
        List<Step> out = new ArrayList<>();
        for (Distinction d : g.distinctions()) {
            if (d.equalSides() || d.a() != place && d.b() != place) {
                continue;
            }
            Optional<Value> by = s.value(d.a() == place ? d.b() : d.a());
            for (Op op : Op.values()) {
                if (by.isPresent() && d.closing(op).isPresent()) {
                    out.add(Step.of(d.id(), op, by.get()));
                }
            }
        }
        return out;
    }
}
