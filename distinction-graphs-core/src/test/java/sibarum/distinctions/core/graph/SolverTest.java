package sibarum.distinctions.core.graph;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The three moves, what they rest on, and what a graph leaves open. Places are numbered in the order written. */
class SolverTest {

    /** A graph on places holding these values, {@code "?"} for one that is not given. */
    private static Graph graph(List<String> given, Distinction... distinctions) {
        List<Place> places = new ArrayList<>();
        for (String g : given) {
            places.add(new Place(places.size(), "p" + places.size(),
                    g.equals("?") ? Optional.empty() : Optional.of(Value.parse(g).orElseThrow()), 0, 0));
        }
        return new Graph(places, List.of(distinctions));
    }

    private static Solution solve(Graph g) {
        return Solver.solve(g, Set.of());
    }

    private static String at(Solution s, int place) {
        return s.value(place).map(Value::toString).orElse("?");
    }

    @Test
    void theSameDistinctionIsReadWhicheverWayItsPlacesAreKnown() {
        Distinction d = Distinction.both(0, 0, 1, 2, 3);
        Solution close = solve(graph(List.of("2", "3", "?", "?"), d));
        assertEquals("5", at(close, 2));
        assertEquals("6", at(close, 3));
        assertEquals(Move.CLOSE, close.found().get(2).move());

        Solution complete = solve(graph(List.of("2", "?", "5", "?"), d));
        assertEquals("3", at(complete, 1));
        assertEquals(Move.COMPLETE, complete.found().get(1).move());
        assertEquals("6", at(complete, 3));
        assertEquals(Set.of(0, 1, 2), complete.restsOn(3));

        Solution open = solve(graph(List.of("?", "?", "5", "6"), d));
        assertEquals("3", at(open, 0));
        assertEquals("2", at(open, 1));
        assertEquals(Move.OPEN, open.found().get(0).move());
        assertEquals(Set.of(0), open.choices());
    }

    /** {@code Core.lean}, {@code reach_I}: void and unit open into i and -i, and which is which is not settled. */
    @Test
    void theFoundationIsAPairThatCancelsBothWays() {
        Graph g = graph(List.of("?", "?", "0", "1"), Distinction.both(0, 0, 1, 2, 3), Distinction.both(1, 2, 3, 3, 2));
        Solution s = solve(g);
        assertEquals("i", at(s, 0));
        assertEquals("-i", at(s, 1));
        assertEquals(List.of(), s.clashes());
        assertEquals(Set.of(0, 1), s.varying());
        assertEquals("-i", at(Solver.solve(g, Set.of(0)), 0));
    }

    /** What both sides close to does not change when they are exchanged, so it does not vary though it rests on them. */
    @Test
    void onlyWhatChangesWithTheChoiceVaries() {
        Solution s = solve(graph(List.of("?", "?", "1", "-1", "?", "?", "2"),
                Distinction.both(0, 0, 1, 2, 3), Distinction.plus(1, 0, 1, 4), Distinction.plus(2, 0, 6, 5)));
        assertEquals("(1 + √5)/2", at(s, 0));
        assertEquals("1", at(s, 4));
        assertEquals(Set.of(0, 1, 5), s.varying());
    }

    /** {1, 2} shares a side with {2, 3}, so the shared one has to be 2: the graph makes the choice. */
    @Test
    void theRestOfTheGraphCanSettleWhichSideIsWhich() {
        Graph g = graph(List.of("?", "?", "?", "3", "2", "5", "6"),
                Distinction.both(0, 0, 1, 3, 4), Distinction.both(1, 1, 2, 5, 6));
        for (Set<Integer> preferred : List.of(Set.<Integer>of(), Set.of(0))) {
            Solution s = Solver.solve(g, preferred);
            assertEquals("1 2 3", at(s, 0) + " " + at(s, 1) + " " + at(s, 2));
            assertEquals(Set.of(0), s.forced());
            assertEquals(Set.of(), s.choices());
            assertEquals(List.of(), s.clashes());
        }
    }

    @Test
    void zeroLeavesTheOtherSideOpenOrFitsNothing() {
        Distinction d = Distinction.times(0, 0, 1, 2);
        Solution anything = solve(graph(List.of("0", "?", "0"), d));
        assertEquals("?", at(anything, 1));
        assertEquals(List.of(), anything.clashes());
        Solution nothing = solve(graph(List.of("0", "?", "1"), d));
        assertEquals(1, nothing.clashes().size());
        assertEquals(Optional.empty(), nothing.clashes().get(0).got());
    }

    @Test
    void givingTooMuchIsAClashAndGivingItTwiceIsNot() {
        Distinction d = Distinction.plus(0, 0, 1, 2);
        assertEquals("4", solve(graph(List.of("2", "2", "5"), d)).clashes().get(0).got().orElseThrow().toString());
        assertEquals(List.of(), solve(graph(List.of("2", "2", "4"), d)).clashes());
    }

    /** A branch holds both sides equal: by + each is half, by × each is a root and its sign is open. */
    @Test
    void equalSides() {
        assertEquals("5/2", at(solve(graph(List.of("?", "5"), Distinction.plus(0, 0, 0, 1))), 0));
        Solution root = solve(graph(List.of("?", "2"), Distinction.times(0, 0, 0, 1)));
        assertEquals("√2", at(root, 0));
        assertEquals(Set.of(0), root.varying());
        assertEquals("4", at(solve(graph(List.of("2", "?"), Distinction.times(0, 0, 0, 1))), 1));
    }

    @Test
    void twoRootsAtOnceAreLeftOpenNotGuessed() {
        Solution s = solve(graph(List.of("√2", "√3", "?"), Distinction.plus(0, 0, 1, 2)));
        assertEquals("?", at(s, 2));
        assertEquals(Set.of(0), s.beyond());
        assertEquals(List.of(), s.clashes());
    }

    /** Each opened pair doubles the ways round, so they are bounded, and a graph past the bound says it was not all tried. */
    @Test
    void manyOpenedPairsEndAndSayTheyWereNotAllTried() {
        List<String> given = new ArrayList<>();
        Distinction[] ds = new Distinction[14];
        for (int i = 0; i < ds.length; i++) {
            given.addAll(List.of("?", "?", "0", "1"));
            ds[i] = Distinction.both(i, 4 * i, 4 * i + 1, 4 * i + 2, 4 * i + 3);
        }
        Solution s = solve(graph(given, ds));
        assertEquals("i", at(s, 0));
        assertEquals("i", at(s, 4 * 13));
        assertTrue(!s.whole());
    }
}
