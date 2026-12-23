package sibarum.distinctions.core.graph;

import org.junit.jupiter.api.Test;
import sibarum.distinctions.core.graph.Controls.Step;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a graph leaves to turn. */
class ControlsTest {

    private static Controls of(List<String> given, Distinction... distinctions) {
        List<Place> places = new ArrayList<>();
        for (String g : given) {
            places.add(new Place(places.size(), "p" + places.size(),
                    g.equals("?") ? Optional.empty() : Value.parse(g), .5f, .5f));
        }
        return Controls.of(new Graph(places, List.of(distinctions)), Set.of());
    }

    private static String handles(Controls c) {
        return String.join(" ", c.handles().stream()
                .map(h -> h.place() + ">" + h.follow().stream().sorted().toList()).toList());
    }

    @Test
    void howManyIsWhatIsLeftFree() {
        Controls settled = of(List.of("2", "?", "5"), Distinction.plus(0, 0, 1, 2));
        assertEquals("", handles(settled));
        assertEquals(Set.of(), settled.switches());
        Controls root = of(List.of("?", "4"), Distinction.times(0, 0, 0, 1));
        assertEquals("", handles(root));
        assertEquals(Set.of(0), root.switches());
        assertEquals("0>[1]", handles(of(List.of("?", "?", "5"), Distinction.plus(0, 0, 1, 2))));
        assertEquals("0>[] 1>[2]", handles(of(List.of("?", "?", "?"), Distinction.plus(0, 0, 1, 2))));
        // x + y = x·y is a curve: beyond the solver as it stands, and one handle settles all of it.
        assertEquals("0>[1, 2]", handles(of(List.of("?", "?", "?"), Distinction.both(0, 0, 1, 2, 2))));
    }

    /** From x there is x·x; from x·x there are two x, so it is x that is handed over. */
    @Test
    void theHandleIsWhatAsksFewerQuestions() {
        Controls c = of(List.of("?", "?"), Distinction.times(0, 1, 1, 0));
        assertEquals("1>[0]", handles(c));
        assertEquals(Set.of(), c.handles().get(0).switches());
    }

    /** Two handles, and neither is a click for the other: what they are held at is nobody's business. */
    @Test
    void onlyWhatTheGraphKnowsIsAStep() {
        Controls c = of(List.of("?", "?", "?", "?"), Distinction.both(0, 0, 1, 2, 3));
        assertEquals("0>[] 1>[2, 3]", handles(c));
        assertTrue(c.handles().stream().allMatch(h -> h.steps().isEmpty()));
        Controls doubled = of(List.of("?", "2", "?"), Distinction.times(0, 0, 1, 2));
        assertEquals("2", doubled.handles().get(0).steps().get(0).by().toString());
    }

    /** A drift has its missing -1 drawn, and what that costs is that x can be anything. */
    @Test
    void aParadoxLeavesSomethingToTurn() {
        Controls c = of(List.of("?", "1"), Distinction.plus(0, 0, 1, 0));
        assertEquals("0>[]", handles(c));
        Step step = c.handles().get(0).steps().get(0);
        assertTrue(step.home().isEmpty(), "and its click never comes home");
    }

    @Test
    void whatIsBeyondThisReadingIsNoHandle() {
        Controls c = of(List.of("?", "?", "2"), Distinction.times(0, 0, 0, 1), Distinction.times(1, 0, 1, 2));
        assertEquals("", handles(c));
        assertEquals(Set.of(0, 1), c.unsaid());
    }

    private static String step(Op op, Value by) {
        Step s = Step.of(0, op, by);
        return s.home().orElse(0) + " " + s.faces().orElse(0);
    }

    private static Value value(long a, long b, long d, long c) {
        return new Value(BigInteger.valueOf(a), BigInteger.valueOf(b), BigInteger.valueOf(d), BigInteger.valueOf(c));
    }

    /** Home, then facing the same way again; 0 is never. */
    @Test
    void aStepComesHomeOrDoesNot() {
        assertEquals("0 0", step(Op.PLUS, Value.ONE));
        assertEquals("1 0", step(Op.PLUS, Value.ZERO));
        assertEquals("1 1", step(Op.TIMES, Value.ONE));
        assertEquals("2 2", step(Op.TIMES, Value.of(-1)));
        assertEquals("0 1", step(Op.TIMES, Value.of(2)));
        assertEquals("0 2", step(Op.TIMES, Value.of(-2)));
        assertEquals("0 0", step(Op.TIMES, Value.ZERO));
        assertEquals("4 4", step(Op.TIMES, value(0, 1, -1, 1)));       // i
        assertEquals("0 8", step(Op.TIMES, value(1, 1, -1, 1)));       // 1 + i, the pair 1/1
        assertEquals("0 0", step(Op.TIMES, value(4, 3, -1, 1)));       // 4 + 3i, the pair 3/4
        assertEquals("6 6", step(Op.TIMES, value(1, 1, -3, 2)));       // a sixth
        assertEquals("0 12", step(Op.TIMES, value(3, 1, -3, 1)));      // a twelfth, and longer
        assertEquals("0 1", step(Op.TIMES, value(1, 1, 5, 2)));        // golden
        assertEquals("0 2", step(Op.TIMES, value(1, -1, 5, 2)));       // the other golden, below 0
        assertEquals("0 1", step(Op.TIMES, value(3, -1, 5, 2)));       // just above 0
        assertEquals("0 1", step(Op.TIMES, value(0, 1, 2, 1)));        // √2
    }

    /** With + alone, what is free is counted by elimination, which knows nothing of the solver. */
    @Test
    void sumsAloneAreFreeAsEliminationCounts() {
        Random random = new Random(3);
        int free = 0;
        for (int i = 0; i < 1500; i++) {
            int n = 3 + random.nextInt(6);
            List<String> given = new ArrayList<>();
            for (int p = 0; p < n; p++) {
                given.add(random.nextInt(4) == 0 ? String.valueOf(random.nextInt(5)) : "?");
            }
            Distinction[] ds = new Distinction[1 + random.nextInt(7)];
            double[][] rows = new double[ds.length][n + 1];
            for (int d = 0; d < ds.length; d++) {
                ds[d] = Distinction.plus(d, random.nextInt(n), random.nextInt(n), random.nextInt(n));
                for (int[] e : new int[][] {{ds[d].a(), 1}, {ds[d].b(), 1}, {ds[d].sum().getAsInt(), -1}}) {
                    if (given.get(e[0]).equals("?")) {
                        rows[d][e[0]] += e[1];
                    } else {
                        rows[d][n] -= e[1] * Integer.parseInt(given.get(e[0]));
                    }
                }
            }
            int rank = rank(rows, n);
            if (rank(rows, n + 1) != rank) {
                continue;   // it contradicts itself, which is Reveal's to test
            }
            int open = (int) given.stream().filter("?"::equals).count();
            Controls c = of(given, ds);
            assertEquals(open - rank, c.handles().size(), given + " " + List.of(ds));
            free += open - rank;
        }
        assertTrue(free > 1000);
    }

    private static int rank(double[][] of, int columns) {
        double[][] m = new double[of.length][];
        for (int r = 0; r < of.length; r++) {
            m[r] = of[r].clone();
        }
        int rank = 0;
        for (int c = 0; c < columns && rank < m.length; c++) {
            int at = rank;
            while (at < m.length && Math.abs(m[at][c]) < 1e-9) {
                at++;
            }
            if (at == m.length) {
                continue;
            }
            double[] row = m[at];
            m[at] = m[rank];
            m[rank] = row;
            for (int r = rank + 1; r < m.length; r++) {
                double by = m[r][c] / row[c];
                for (int k = c; k < row.length; k++) {
                    m[r][k] -= by * row[k];
                }
            }
            rank++;
        }
        return rank;
    }
}
