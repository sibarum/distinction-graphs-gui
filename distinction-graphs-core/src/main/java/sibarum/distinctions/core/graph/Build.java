package sibarum.distinctions.core.graph;

import sibarum.distinctions.core.graph.Joined.Role;
import sibarum.distinctions.core.graph.Joined.Use;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Making a graph: every change to what is in one, as a function from a graph to the next. What is new is put in the
 * clear ({@link Spots}), what is in its way moves over unless the person placed it ({@link Clear}), and it is named with the first letter not in use.
 */
public final class Build {

    /** What {@link #letter} calls a place, so one the person has not named. */
    private static final String LETTER = "[a-z][0-9]*";

    /** A graph, and what in it is new or was changed: a place's id, or a distinction's. */
    public record Built(Graph graph, int id) {
    }

    private Build() {
    }

    /** One more place, connected to nothing. */
    public static Built place(Graph g) {
        Built b = fresh(g, .5f, .5f);
        return new Built(Spots.settle(b.graph(), Set.of(b.id()), OptionalInt.empty()), b.id());
    }

    /** {@code place} opened: a new pair that closes to it by {@code op}, and a new place for the other closing. */
    public static Built open(Graph g, int place, Op op) {
        Place from = g.place(place);
        Built a = fresh(g, from.x(), from.y());
        Built b = fresh(a.graph(), from.x(), from.y());
        Built other = fresh(b.graph(), from.x(), from.y());
        int sum = op == Op.PLUS ? place : other.id();
        int product = op == Op.PLUS ? other.id() : place;
        Built d = with(other.graph(), Distinction.both(next(g), a.id(), b.id(), sum, product));
        return new Built(Spots.settle(d.graph(), Set.of(a.id(), b.id(), other.id()), OptionalInt.of(d.id())), other.id());
    }

    /** A new distinction with these two sides, closing to two new places. One place twice is a pair with equal sides. */
    public static Built close(Graph g, int a, int b) {
        float x = (g.place(a).x() + g.place(b).x()) / 2;
        float y = (g.place(a).y() + g.place(b).y()) / 2;
        Built sum = fresh(g, x, y);
        Built product = fresh(sum.graph(), x, y);
        Built d = with(product.graph(), Distinction.both(next(g), a, b, sum.id(), product.id()));
        return new Built(Spots.settle(d.graph(), Set.of(sum.id(), product.id()), OptionalInt.of(d.id())), d.id());
    }

    /** Why {@code a} and {@code b} cannot be one place, or empty when they can. */
    public static Optional<String> apart(Graph g, int a, int b) {
        Optional<Value> x = g.place(a).given();
        Optional<Value> y = g.place(b).given();
        return a == b ? Optional.of("That is the same place.")
                : x.isPresent() && y.isPresent() && !x.equals(y)
                ? Optional.of(g.place(a).label() + " is given " + x.get() + " and " + g.place(b).label() + " is given "
                        + y.get() + ". Let one go first.")
                : Optional.empty();
    }

    /** {@code b} made the place {@code a} is, with whatever either was given. {@code a} remembers {@code b}, for {@link #part}. */
    public static Built join(Graph g, int a, int b) {
        Joined joined = new Joined(g.place(b), g.place(a).given(), Graph.uses(g.distinctions(), b));
        List<Joined> all = new ArrayList<>(g.place(a).joined());
        all.add(joined);
        List<Distinction> ds = g.distinctions().stream().map(d -> new Distinction(d.id(), d.a() == b ? a : d.a(),
                d.b() == b ? a : d.b(), swap(d.sum(), b, a), swap(d.product(), b, a))).toList();
        return new Built(Clear.clear(new Graph(g.places().stream().filter(p -> p.id() != b)
                .map(p -> p.id() == a ? p.giving(joined.after()).taking(all) : p).toList(), ds)), a);
    }

    /** How many times distinctions name {@code place}. */
    public static int uses(Graph g, int place) {
        return Graph.uses(g.distinctions(), place).size();
    }

    /**
     * {@code place} parted. One that was joined gives back the last place it took in, as that was. One that was not is
     * shared: the first distinction to name it keeps it, and every other use has a place of its own.
     */
    public static Graph part(Graph g, int place) {
        List<Joined> joined = g.place(place).joined();
        return joined.isEmpty() ? split(g, place) : unjoin(g, g.place(place), joined.get(joined.size() - 1));
    }

    /**
     * {@code from} without {@code j}, which has a place again. Each is given what it was before. A value given since, or let
     * go, was said of the one place there is now, so it stays there and the other is open.
     */
    private static Graph unjoin(Graph g, Place from, Joined j) {
        boolean same = from.given().equals(j.after());
        int id = g.places().stream().anyMatch(p -> p.id() == j.was().id()) ? free(g) : j.was().id();
        boolean taken = j.was().label().matches(LETTER) && g.places().stream().anyMatch(p -> p.label().equals(j.was().label()));
        Place back = new Place(id, taken ? letter(g) : j.was().label(), same ? j.was().given() : Optional.empty(),
                j.was().x(), j.was().y(), j.was().placed(), j.was().joined());
        List<Place> places = new ArrayList<>(g.places());
        places.replaceAll(p -> p == from ? p.giving(same ? j.before() : p.given())
                .taking(p.joined().subList(0, p.joined().size() - 1)) : p);
        places.add(back);
        List<Distinction> ds = g.distinctions().stream().map(d -> new Distinction(d.id(),
                j.uses().contains(new Use(d.id(), Role.A)) ? id : d.a(),
                j.uses().contains(new Use(d.id(), Role.B)) ? id : d.b(),
                j.uses().contains(new Use(d.id(), Role.PLUS)) ? OptionalInt.of(id) : d.sum(),
                j.uses().contains(new Use(d.id(), Role.TIMES)) ? OptionalInt.of(id) : d.product())).toList();
        return Clear.clear(new Graph(places, ds));
    }

    private static Graph split(Graph g, int place) {
        Parting p = new Parting(g, g.place(place));
        List<Distinction> ds = new ArrayList<>();
        for (Distinction d : g.distinctions()) {
            int a = p.next(d.a());
            int b = p.next(d.b());
            ds.add(new Distinction(d.id(), a, b, p.next(d.sum()), p.next(d.product())));
        }
        return Spots.settle(new Graph(p.graph.places(), ds), p.fresh, OptionalInt.empty());
    }

    private static final class Parting {
        private final Place from;
        private Graph graph;
        private final Set<Integer> fresh = new HashSet<>();
        private boolean kept;

        Parting(Graph graph, Place from) {
            this.graph = graph;
            this.from = from;
        }

        int next(int place) {
            if (place != from.id()) {
                return place;
            }
            if (!kept) {
                kept = true;
                return place;
            }
            Built b = fresh(graph, from.x(), from.y());
            fresh.add(b.id());
            graph = b.graph().with(b.id(), p -> new Place(p.id(), from.label(), from.given(), p.x(), p.y()));
            return b.id();
        }

        OptionalInt next(OptionalInt place) {
            return place.isPresent() ? OptionalInt.of(next(place.getAsInt())) : place;
        }
    }

    /**
     * {@code place} gone. A distinction it was a side of goes with it; one it was a closing of loses that closing, and
     * goes only when it was the last.
     */
    public static Graph withoutPlace(Graph g, int place) {
        List<Distinction> ds = new ArrayList<>();
        for (Distinction d : g.distinctions()) {
            OptionalInt sum = drop(d.sum(), place);
            OptionalInt product = drop(d.product(), place);
            if (d.a() != place && d.b() != place && (sum.isPresent() || product.isPresent())) {
                ds.add(new Distinction(d.id(), d.a(), d.b(), sum, product));
            }
        }
        return new Graph(g.places().stream().filter(p -> p.id() != place).toList(), ds);
    }

    /** {@code distinction} gone, and its places left. */
    public static Graph withoutDistinction(Graph g, int distinction) {
        return new Graph(g.places(), g.distinctions().stream().filter(d -> d.id() != distinction).toList());
    }

    /**
     * {@code g} without its loose ends: every distinction none of whose places is in {@code settled} or was named, then
     * every such place that nothing names any more. The first place stays when that would be all of it.
     */
    public static Graph withoutLoose(Graph g, Set<Integer> settled) {
        Set<Integer> kept = new HashSet<>(settled);
        g.places().stream().filter(p -> !p.label().matches(LETTER)).forEach(p -> kept.add(p.id()));
        List<Distinction> ds = g.distinctions().stream().filter(d -> d.places().stream().anyMatch(kept::contains)).toList();
        ds.forEach(d -> kept.addAll(d.places()));
        List<Place> places = g.places().stream().filter(p -> kept.contains(p.id())).toList();
        return new Graph(places.isEmpty() ? g.places().stream().limit(1).toList() : places, ds);
    }

    private static Built with(Graph g, Distinction d) {
        List<Distinction> ds = new ArrayList<>(g.distinctions());
        ds.add(d);
        return new Built(new Graph(g.places(), ds), d.id());
    }

    private static int next(Graph g) {
        return g.distinctions().stream().mapToInt(Distinction::id).max().orElse(-1) + 1;
    }

    private static OptionalInt swap(OptionalInt place, int from, int to) {
        return place.isPresent() && place.getAsInt() == from ? OptionalInt.of(to) : place;
    }

    private static OptionalInt drop(OptionalInt place, int gone) {
        return place.isPresent() && place.getAsInt() == gone ? OptionalInt.empty() : place;
    }

    private static int free(Graph g) {
        return g.places().stream().mapToInt(Place::id).max().orElse(-1) + 1;
    }

    private static Built fresh(Graph g, float x, float y) {
        int id = free(g);
        List<Place> places = new ArrayList<>(g.places());
        places.add(new Place(id, letter(g), Optional.empty(), x, y));
        return new Built(new Graph(places, g.distinctions()), id);
    }

    private static String letter(Graph g) {
        Set<String> used = new HashSet<>();
        g.places().forEach(p -> used.add(p.label()));
        for (int i = 0; ; i++) {
            String label = (char) ('a' + i % 26) + (i < 26 ? "" : String.valueOf(i / 26));
            if (!used.contains(label)) {
                return label;
            }
        }
    }
}
