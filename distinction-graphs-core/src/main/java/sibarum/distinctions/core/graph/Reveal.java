package sibarum.distinctions.core.graph;

import sibarum.distinctions.core.graph.Solution.Clash;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * A paradox is an undrawn distinction. Where two different values meet at one place, what the sides close to and what the
 * place is, they are not one place: the first is a side of a distinction that closes to the second, and completing it
 * says what the other side is. {@code 2 + 2 = 5} is {@code {4, 1}} closing to 5, with the 1 not drawn yet.
 *
 * <p>So this draws it, and what is left is an ordinary graph that the ordinary moves read, with every closing holding.
 * Nothing is drawn while any way round fits without it. What is drawn is worked out from the graph each time and is
 * never part of it: the graph given here is not changed, and when the two values agree there is nothing to draw.
 *
 * <p>The new distinction closes by +, which always has another side; by ×, nothing takes 0 to 1.
 *
 * <p>The two can differ without either being known: {@code x + 1} is 1 more than {@code x} whatever {@code x} is, so
 * {@code x + 1 = x} is missing -1, and then {@code x} can be anything ({@link Loops}).
 */
public final class Reveal {

    /**
     * One distinction that was not drawn.
     *
     * @param at      the distinction whose sides did not close to {@code door}
     * @param op      the way they did not
     * @param drawn   the new distinction, {@code {got, missing}} closing to {@code door} by +
     * @param door    the place where the two values met
     * @param got     the new place for what the sides of {@code at} do close to
     * @param missing the new place for the rest
     */
    public record Undrawn(int at, Op op, int drawn, int door, int got, int missing) {
    }

    /** {@code graph} is the one asked about with every {@code undrawn} drawn, and {@code solution} what it says. */
    public record Revealed(Graph graph, Solution solution, List<Undrawn> undrawn) {

        public Revealed {
            undrawn = List.copyOf(undrawn);
        }
    }

    private Reveal() {
    }

    /** {@code graph} read as {@link Solver#solve} does, with what is missing drawn until every closing holds. */
    public static Revealed reveal(Graph graph, Set<Integer> exchanged) {
        Graph g = graph;
        List<Undrawn> undrawn = new ArrayList<>();
        Solution s = Solver.solve(g, exchanged);
        // A closing drawn anew goes to a place with nothing else to say, so it always holds: each is drawn once at most.
        while (!s.clashes().isEmpty()) {
            Clash c = s.clashes().get(0);
            int got = g.places().stream().mapToInt(Place::id).max().orElseThrow() + 1;
            int drawn = g.distinctions().stream().mapToInt(Distinction::id).max().orElseThrow() + 1;
            int door = g.distinction(c.distinction()).closing(c.op()).orElseThrow();
            Undrawn u = new Undrawn(c.distinction(), c.op(), drawn, door, got, got + 1);
            g = draw(g, u);
            undrawn.add(u);
            s = Solver.solve(g, exchanged);
        }
        return new Revealed(g, s, undrawn);
    }

    private static Graph draw(Graph g, Undrawn u) {
        Place door = g.place(u.door());
        List<Place> places = new ArrayList<>(g.places());
        places.add(new Place(u.got(), "so far", Optional.empty(), door.x(), door.y()));
        places.add(new Place(u.missing(), "missing", Optional.empty(), door.x(), door.y()));
        List<Distinction> ds = new ArrayList<>();
        for (Distinction d : g.distinctions()) {
            ds.add(d.id() != u.at() ? d : new Distinction(d.id(), d.a(), d.b(),
                    u.op() == Op.PLUS ? OptionalInt.of(u.got()) : d.sum(),
                    u.op() == Op.TIMES ? OptionalInt.of(u.got()) : d.product()));
        }
        ds.add(Distinction.plus(u.drawn(), u.got(), u.missing(), u.door()));
        return new Graph(places, ds);
    }
}
