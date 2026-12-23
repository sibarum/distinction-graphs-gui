package sibarum.distinctions.core.graph;

import org.junit.jupiter.api.Test;
import sibarum.distinctions.core.graph.Solution.Loop;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What no single move reaches. Place 0 is the x of each graph's comment. */
class LoopsTest {

    private static Graph graph(List<String> given, Distinction... distinctions) {
        List<Place> places = new ArrayList<>();
        for (String g : given) {
            places.add(new Place(places.size(), "p" + places.size(),
                    g.equals("?") ? Optional.empty() : Value.parse(g), .5f, .5f));
        }
        return new Graph(places, List.of(distinctions));
    }

    private static Solution solve(List<String> given, Distinction... distinctions) {
        return Solver.solve(graph(given, distinctions), Set.of());
    }

    private static String at(Solution s, int place) {
        return s.value(place).map(Value::toString).orElse("?");
    }

    private static String code(Solution s) {
        assertEquals(1, s.loops().size());
        return s.loops().get(0).code().toString();
    }

    @Test
    void aLoopThatChangesItsSizeSettles() {
        Solution twice = solve(List.of("?"), Distinction.plus(0, 0, 0, 0));             // x + x = x
        assertEquals("0", at(twice, 0));
        assertEquals("[0, -1, 0]", code(twice));
        assertEquals(Move.LOOP, twice.found().get(0).move());
        Solution doubled = solve(List.of("?", "2"), Distinction.times(0, 0, 1, 0));     // x·2 = x
        assertEquals("0", at(doubled, 0));
        Solution grows = solve(List.of("?", "2", "?", "1"),                             // 2x + 1 = x
                Distinction.times(0, 0, 1, 2), Distinction.plus(1, 2, 3, 0));
        assertEquals("-1 -2", at(grows, 0) + " " + at(grows, 2));
        assertEquals(List.of(), grows.clashes());
        Solution liar = solve(List.of("?", "?", "1", "0"),                              // y = 1 - x, x + 0 = y
                Distinction.plus(0, 0, 1, 2), Distinction.plus(1, 0, 3, 1));
        assertEquals("1/2 1/2", at(liar, 0) + " " + at(liar, 1));
    }

    @Test
    void aLoopThatComesBackUnchangedFitsNothingOrAnything() {
        Solution drift = solve(List.of("?", "1"), Distinction.plus(0, 0, 1, 0));        // x + 1 = x
        assertEquals("?", at(drift, 0));
        assertEquals("[0, 0, -1]", code(drift));
        assertFalse(drift.loops().get(0).fits());
        assertEquals("1", drift.loops().get(0).off().orElseThrow().toString());
        assertEquals(1, drift.clashes().size());
        assertEquals("[0, 0, -2]", code(solve(List.of("?", "2"), Distinction.plus(0, 0, 1, 0))));
        Solution still = solve(List.of("?", "0"), Distinction.plus(0, 0, 1, 0));        // x + 0 = x
        assertEquals("?", at(still, 0));
        assertEquals(List.of(), still.clashes());
        assertEquals(List.of(), still.loops());
    }

    /** No distinction in x·(x + 1) = 1 has fewer than two open places, and it is a golden pair. */
    @Test
    void aLoopCanBeAnOpenedPair() {
        Graph g = graph(List.of("?", "?", "1"), Distinction.plus(0, 0, 2, 1), Distinction.times(1, 0, 1, 2));
        Solution s = Solver.solve(g, Set.of());
        assertEquals("(-1 + √5)/2 (1 + √5)/2", at(s, 0) + " " + at(s, 1));
        assertEquals(Set.of(1), s.choices());
        assertEquals(Set.of(0, 1), s.varying());
        assertEquals("(-1 - √5)/2", at(Solver.solve(g, Set.of(1)), 0));
        Solution own = solve(List.of("?"), Distinction.times(0, 0, 0, 0));              // x·x = x
        assertEquals("1", at(own, 0));
        assertEquals(1, own.choices().size());
    }

    @Test
    void severalDistinctionsSettleTogetherWhatNoneDoesAlone() {
        Solution triangle = solve(List.of("?", "?", "?", "5", "3", "4"),
                Distinction.plus(0, 0, 1, 3), Distinction.plus(1, 0, 2, 4), Distinction.plus(2, 1, 2, 5));
        assertEquals("2 3 1", at(triangle, 0) + " " + at(triangle, 1) + " " + at(triangle, 2));
        assertEquals(Set.of(3, 4, 5), triangle.restsOn(0));
        // The golden pair's two closings, said by two distinctions.
        Solution apart = solve(List.of("?", "?", "1", "-1"), Distinction.plus(0, 0, 1, 2), Distinction.times(1, 0, 1, 3));
        assertEquals("(1 + √5)/2 (1 - √5)/2", at(apart, 0) + " " + at(apart, 1));
    }

    /** x·y = x is 1 for y, or anything at all for y when x is 0: neither may be claimed. */
    @Test
    void nothingIsDividedByWhatCouldBeNothing() {
        Solution s = solve(List.of("?", "?"), Distinction.times(0, 0, 1, 0));
        assertEquals("? ?", at(s, 0) + " " + at(s, 1));
        assertEquals(List.of(), s.clashes());
    }

    /** A cube is more than one root can say. */
    @Test
    void aLoopBeyondThisReadingSaysSo() {
        Solution s = solve(List.of("?", "?", "2"), Distinction.times(0, 0, 0, 1), Distinction.times(1, 0, 1, 2));
        assertEquals("?", at(s, 0));
        assertEquals(Set.of(0, 1), s.beyond(), "from either place");
        assertEquals(List.of(), s.clashes());
    }

    /**
     * Against every way of filling the open places with whole numbers from -5 to 5: where one fits, the graph is never said
     * not to hold, and nothing said to be settled is anything else in it.
     */
    @Test
    void nothingThatFitsIsEverRuledOut() {
        Random random = new Random(7);
        int loops = 0;
        int fitted = 0;
        for (int i = 0; i < 6000; i++) {
            int n = 2 + random.nextInt(5);
            List<String> given = new ArrayList<>();
            List<Integer> open = new ArrayList<>();
            for (int p = 0; p < n; p++) {
                boolean o = open.size() < 3 && random.nextInt(2) == 0;
                if (o) {
                    open.add(p);
                }
                given.add(o ? "?" : String.valueOf(random.nextInt(7) - 3));
            }
            Distinction[] ds = new Distinction[1 + random.nextInt(3)];
            for (int d = 0; d < ds.length; d++) {
                OptionalInt c = OptionalInt.of(random.nextInt(n));
                boolean plus = random.nextBoolean();
                ds[d] = new Distinction(d, random.nextInt(n), random.nextInt(n), plus ? c : OptionalInt.empty(),
                        plus ? OptionalInt.empty() : c);
            }
            Graph g = graph(given, ds);
            Solution s = Solver.solve(g, Set.of());
            loops += s.loops().isEmpty() ? 0 : 1;
            int[] v = new int[n];
            for (int p = 0; p < n; p++) {
                v[p] = given.get(p).equals("?") ? 0 : Integer.parseInt(given.get(p));
            }
            int ways = (int) Math.pow(11, open.size());
            for (int w = 0; w < ways; w++) {
                int rest = w;
                for (int p : open) {
                    v[p] = rest % 11 - 5;
                    rest /= 11;
                }
                boolean fits = true;
                for (Distinction d : ds) {
                    fits &= d.sum().isPresent() ? v[d.a()] + v[d.b()] == v[d.sum().getAsInt()]
                            : v[d.a()] * v[d.b()] == v[d.product().orElseThrow()];
                }
                if (fits) {
                    fitted++;
                    assertEquals(List.of(), s.clashes(), g + " fits " + java.util.Arrays.toString(v));
                    for (int p : open) {
                        if (s.value(p).isPresent() && !s.varying().contains(p)) {
                            assertEquals(String.valueOf(v[p]), at(s, p), g + " fits " + java.util.Arrays.toString(v));
                        }
                    }
                }
            }
        }
        assertTrue(loops > 500 && fitted > 1000, "too few to say much: " + loops + ", " + fitted);
    }
}
