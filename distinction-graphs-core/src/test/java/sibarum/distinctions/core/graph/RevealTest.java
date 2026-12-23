package sibarum.distinctions.core.graph;

import org.junit.jupiter.api.Test;
import sibarum.distinctions.core.graph.Reveal.Revealed;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A paradox is an undrawn distinction, and once it is drawn every closing holds. */
class RevealTest {

    private static Graph graph(List<String> given, Distinction... distinctions) {
        List<Place> places = new ArrayList<>();
        for (String g : given) {
            places.add(new Place(places.size(), "p" + places.size(),
                    g.equals("?") ? Optional.empty() : Value.parse(g), .5f, .5f));
        }
        return new Graph(places, List.of(distinctions));
    }

    /** What is missing, in the order it was drawn. */
    private static String missing(Graph g) {
        Revealed r = Reveal.reveal(g, Set.of());
        assertEquals(List.of(), r.solution().clashes());
        return String.join(" ", r.undrawn().stream()
                .map(u -> r.solution().value(u.missing()).map(Value::toString).orElse("?")).toList());
    }

    @Test
    void twoAndTwoMakeFiveWithAOneNotDrawn() {
        Graph g = graph(List.of("2", "2", "5"), Distinction.plus(0, 0, 1, 2));
        Revealed r = Reveal.reveal(g, Set.of());
        assertEquals(1, r.undrawn().size());
        Reveal.Undrawn u = r.undrawn().get(0);
        assertEquals("4", r.solution().value(u.got()).orElseThrow().toString());
        assertEquals("1", r.solution().value(u.missing()).orElseThrow().toString());
        assertEquals(Move.COMPLETE, r.solution().found().get(u.missing()).move(), "it is completed, as any pair is");
        assertEquals("5", r.solution().value(2).orElseThrow().toString(), "nothing given is changed");
        assertEquals(Set.of(0, 1, 2, u.got()), r.solution().restsOn(u.missing()));
    }

    @Test
    void whatHoldsHasNothingToDraw() {
        Graph g = graph(List.of("2", "2", "4"), Distinction.plus(0, 0, 1, 2));
        assertSame(g, Reveal.reveal(g, Set.of()).graph());
        // Only one way round fits, so there is another option.
        Graph shared = graph(List.of("?", "?", "?", "3", "2", "5", "6"),
                Distinction.both(0, 0, 1, 3, 4), Distinction.both(1, 1, 2, 5, 6));
        assertEquals("", missing(shared));
    }

    /** {0, ?} closes to 0 by × whatever the other side is, so all of the closing is missing. */
    @Test
    void dividingByNothingIsMissingAllOfIt() {
        assertEquals("1", missing(graph(List.of("0", "?", "1"), Distinction.times(0, 0, 1, 2))));
        assertEquals("2", missing(graph(List.of("0", "?", "2"), Distinction.times(0, 0, 1, 2))));
        assertEquals("", missing(graph(List.of("0", "?", "0"), Distinction.times(0, 0, 1, 2))));
    }

    /** Signs where each pair can agree and all three cannot: 1 is wanted where -1 is, on whichever line it is found. */
    @Test
    void whatFitsEverywhereButAsAWholeIsMissingOne() {
        Graph g = graph(List.of("?", "?", "?", "1", "-1"),
                Distinction.times(0, 0, 0, 3), Distinction.times(1, 1, 1, 3), Distinction.times(2, 2, 2, 3),
                Distinction.times(3, 0, 1, 3), Distinction.times(4, 1, 2, 3), Distinction.times(5, 0, 2, 4));
        assertEquals("2", missing(g));
        assertEquals(1, Reveal.reveal(g, Set.of(0)).undrawn().size());
    }

    /** {x, 1} closing to x is off by 1 whatever x is. With -1 drawn, x can be anything, so it is still open. */
    @Test
    void aLoopNoValueFitsIsMissingWhatItIsOffBy() {
        Graph drift = graph(List.of("?", "1"), Distinction.plus(0, 0, 1, 0));
        assertEquals("-1", missing(drift));
        assertEquals(Optional.empty(), Reveal.reveal(drift, Set.of()).solution().value(0));
        assertEquals("-2", missing(graph(List.of("?", "2"), Distinction.plus(0, 0, 1, 0))));
        assertEquals("-1 -2", missing(graph(List.of("?", "1", "2"),
                Distinction.plus(0, 0, 1, 0), Distinction.plus(1, 0, 2, 0))), "two at one place, and neither is lost");
    }

    /** Whatever is put together, it ends with every closing holding, each drawn at most once, and nothing given changed. */
    @Test
    void anyGraphIsLeftWithNothingThatDoesNotHold() {
        Random random = new Random(1);
        int drew = 0;
        for (int i = 0; i < 3000; i++) {
            List<String> given = new ArrayList<>();
            int n = 2 + random.nextInt(6);
            for (int p = 0; p < n; p++) {
                given.add(random.nextInt(3) == 0 ? "?" : String.valueOf(random.nextInt(7) - 3));
            }
            Distinction[] ds = new Distinction[1 + random.nextInt(5)];
            int closings = 0;
            for (int d = 0; d < ds.length; d++) {
                int kind = random.nextInt(3);
                OptionalInt sum = kind == 1 ? OptionalInt.empty() : OptionalInt.of(random.nextInt(n));
                OptionalInt product = kind == 0 ? OptionalInt.empty() : OptionalInt.of(random.nextInt(n));
                ds[d] = new Distinction(d, random.nextInt(n), random.nextInt(n), sum, product);
                closings += kind == 2 ? 2 : 1;
            }
            Graph g = graph(given, ds);
            Solution before = Solver.solve(g, Set.of());
            Revealed r = Reveal.reveal(g, Set.of());
            assertEquals(List.of(), r.solution().clashes(), g.toString());
            assertEquals(before.clashes().isEmpty(), r.undrawn().isEmpty(), g.toString());
            assertTrue(r.undrawn().size() <= closings, g.toString());
            assertEquals(g.places(), r.graph().places().subList(0, n));
            drew += r.undrawn().isEmpty() ? 0 : 1;
        }
        assertTrue(drew > 500, "too few needed anything drawn to say much: " + drew);
    }
}
