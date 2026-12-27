package sibarum.distinctions.core.world;

import org.junit.jupiter.api.Test;
import sibarum.distinctions.core.graph.Value;
import sibarum.distinctions.core.world.Grid.At;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTest {

    private static final Grid BOARD = Grid.of(9, 9);

    private static World<At, Quaternion> world(long seed) {
        return Axes.world(BOARD, seed).orElseThrow();
    }

    private static Walk<At, Being, Quaternion, Value> start(long seed) {
        return Axes.start(world(seed), BOARD.centre());
    }

    private static <T> T any(List<T> of, Random random) {
        return of.get(random.nextInt(of.size()));
    }

    private static Value plus(Value a, Value b) {
        return a.plus(b).orElseThrow();
    }

    private static Quaternion after(Quaternion c, Quaternion... nodes) {
        for (Quaternion n : nodes) {
            c = Axes.MEETING.meet(Being.fresh(c), n).character().life();
        }
        return c;
    }

    // ------------------------------------------------------------------ the lattice

    @Test
    void aGridHasAnyDimensionAndDoesNotWrap() {
        assertEquals(81, BOARD.nodes().size());
        assertEquals(At.of(4, 4), BOARD.centre());
        assertEquals(4, BOARD.neighbours(BOARD.centre()).size());
        assertEquals(2, BOARD.neighbours(At.of(0, 0)).size());
        assertEquals(6, Grid.of(3, 3, 3).neighbours(At.of(1, 1, 1)).size());
        for (At n : BOARD.nodes()) {
            BOARD.neighbours(n).forEach(to -> assertTrue(BOARD.neighbours(to).contains(n)));
        }
    }

    // ------------------------------------------------------------------ the laws

    @Test
    void everyNodeIsTheFoundationPairAndEveryEdgeClosesToOne() {
        for (Quaternion b : Axes.KINDS) {
            Pair node = new Pair(b, b.negated());
            assertEquals(Quaternion.ZERO, node.sum());
            assertEquals(Quaternion.ONE, node.product());
            for (Quaternion o : Axes.KINDS) {
                assertEquals(Quaternion.ONE, Pair.mixed(b, o).product());
            }
        }
    }

    @Test
    void neighboursShareOneOfThreeAmounts() {
        Set<String> amounts = new HashSet<>();
        for (Quaternion a : Axes.KINDS) {
            for (Quaternion b : Axes.KINDS) {
                if (Axes.beside(a, b)) {
                    amounts.add(Axes.shared(a, b).toString().replace("-", ""));
                }
            }
        }
        assertEquals(Set.of("0", "4/9", "8/9"), amounts);
    }

    @Test
    void aWorldKeepsItsLawsAndItsSeed() {
        for (int seed = 0; seed < 20; seed++) {
            World<At, Quaternion> w = world(seed);
            for (Law<At, Quaternion> law : w.laws()) {
                assertTrue(law.holds().test(law.over().stream().map(w::tile).toList()));
            }
            assertEquals(w.tiles(), world(seed).tiles());
        }
        assertNotEquals(world(1).tiles(), world(2).tiles());
    }

    /** Nothing says how far one can see: one neighbour's colour leaves two, and two different ones leave one. */
    @Test
    void whatFollowsStopsWhereTooMuchIsUnknown() {
        World<At, Quaternion> w = world(0);
        Known<At, Quaternion> none = Known.nothing(BOARD, w.kinds(), w.laws());
        At n = BOARD.centre();
        assertEquals(24, none.at(n).size());
        Known<At, Quaternion> one = none.learn(n.step(0, 1), t -> Axes.colour(t) == 0);
        assertEquals(16, one.at(n).size());
        assertEquals(24, one.at(n.step(0, -1)).size());
        Known<At, Quaternion> two = one.learn(n.step(0, -1), t -> Axes.colour(t) == 1);
        assertEquals(8, two.at(n).size());
        assertTrue(two.at(n).stream().allMatch(t -> Axes.colour(t) == 2));
        assertEquals(16, two.at(n.step(1, 1)).size());
        assertTrue(two.learn(n, t -> Axes.colour(t) == 0).broken());
    }

    /** A law may name one node, or a ring of them, and is read from any of its nodes. */
    @Test
    void lawsAreOverAnyNumberOfNodes() {
        Grid square = Grid.of(2, 2);
        List<At> ring = List.of(At.of(0, 0), At.of(0, 1), At.of(1, 1), At.of(1, 0));
        List<Law<At, Integer>> laws = List.of(
                new Law<>(ring, t -> t.stream().mapToInt(Integer::intValue).sum() == 5),
                new Law<>(List.of(At.of(0, 0)), t -> t.get(0) == 1));
        Known<At, Integer> k = Known.nothing(square, List.of(0, 1, 2), laws);
        assertEquals(Optional.of(1), k.settled(At.of(0, 0)));
        assertEquals(3, k.at(At.of(1, 1)).size());
        Known<At, Integer> more = k.learn(At.of(0, 1), t -> t == 0);
        assertEquals(Optional.of(2), more.settled(At.of(1, 1)));
        assertEquals(Optional.of(2), more.settled(At.of(1, 0)));
        Map<At, Integer> tiles = World.grow(square, List.of(0, 1, 2), laws, 3).orElseThrow().tiles();
        assertEquals(5, tiles.values().stream().mapToInt(Integer::intValue).sum());
        assertTrue(World.grow(Grid.of(2, 2), List.of(0), laws, 3).isEmpty());
    }

    // ------------------------------------------------------------------ a turn

    /** What the character lost is what the nodes kept, exactly, for as long as anyone likes. */
    @Test
    void nothingIsLostBetweenThem() {
        Random random = new Random(5);
        for (int seed = 0; seed < 20; seed++) {
            Walk<At, Being, Quaternion, Value> w = start(seed);
            assertEquals(Value.ONE, w.character().life().square());
            for (int i = 0; i < 40 && !w.over(); i++) {
                w = w.step(any(w.moves(), random));
                Value all = w.character().life().square();
                for (List<Value> kept : w.kept().values()) {
                    for (Value k : kept) {
                        all = plus(all, k.times(k).orElseThrow());
                    }
                }
                assertEquals(Value.ONE, all);
            }
        }
    }

    @Test
    void waitingIsAQuarterTurnAndCostsNothing() {
        for (int seed = 0; seed < 20; seed++) {
            Walk<At, Being, Quaternion, Value> w = start(seed);
            assertTrue(Axes.shared(w.character().life(), w.stay().character().life()).isZero());
            assertEquals(w.character().life().negated(), w.stay().stay().character().life());
            assertEquals(w.character().life(), w.stay().stay().stay().stay().character().life());
        }
    }

    @Test
    void orderMatters() {
        int differ = 0;
        int all = 0;
        for (Quaternion a : Axes.KINDS) {
            for (Quaternion b : Axes.KINDS) {
                if (Axes.beside(a, b)) {
                    Quaternion c = Axes.KINDS.get(0);
                    all++;
                    differ += after(c, a, b).equals(after(c, b, a)) ? 0 : 1;
                }
            }
        }
        assertTrue(differ > all / 2, differ + " of " + all);
    }

    /** Two characters on one path never grow further apart. */
    @Test
    void similarHistoriesStaySimilar() {
        Random random = new Random(9);
        for (int run = 0; run < 100; run++) {
            Quaternion c = any(Axes.KINDS, random);
            Quaternion d = any(Axes.KINDS, random);
            for (int i = 0; i < 20; i++) {
                Value before = c.minus(d).square();
                Quaternion n = any(Axes.KINDS, random);
                c = after(c, n);
                d = after(d, n);
                Value lost = before.minus(c.minus(d).square()).orElseThrow();
                assertTrue(lost.a().signum() >= 0);
            }
        }
    }

    @Test
    void aNodeThatIsWhatTheCharacterIsAbsorbsIt() {
        World<At, Quaternion> w = world(0);
        At n = BOARD.centre();
        Walk<At, Being, Quaternion, Value> gone = Walk.start(w, Axes.MEETING, n, Being.fresh(w.tile(n)));
        assertTrue(gone.over());
        assertEquals(List.of(Value.ONE), gone.kept().get(n));
        assertEquals(List.of(), gone.moves());
        assertThrows(IllegalArgumentException.class, gone::stay);
        // The life is over, and what it had been through is not.
        assertEquals(Quaternion.ONE.plus(w.tile(n)), gone.character().phase());
    }

    @Test
    void thePhaseForgetsNothing() {
        Random random = new Random(4);
        for (int run = 0; run < 100; run++) {
            Being c = Being.fresh(any(Axes.KINDS, random));
            Being d = c;
            for (int i = 0; i < 5; i++) {
                c = Axes.MEETING.meet(c, any(Axes.KINDS, random)).character();
                d = Axes.MEETING.meet(d, any(Axes.KINDS, random)).character();
            }
            Value alike = c.alike(d);
            for (int i = 0; i < 10; i++) {
                Quaternion n = any(Axes.KINDS, random);
                c = Axes.MEETING.meet(c, n).character();
                d = Axes.MEETING.meet(d, n).character();
                assertEquals(alike, c.alike(d));
            }
        }
    }

    @Test
    void thePhaseCountsTurnsAndKnowsTheirOrder() {
        Walk<At, Being, Quaternion, Value> w = start(3);
        for (int i = 0; i < 8; i++) {
            assertEquals(Value.of(1L << w.turns()), w.character().phase().square());
            w = w.stay();
        }
        // Four turns of waiting turn its sign, where two turn the sign of the life.
        Being now = w.character();
        assertEquals(now.phase().times(Value.of(-4)), w.stay().stay().stay().stay().character().phase());
        Quaternion a = Axes.KINDS.get(0);
        Quaternion b = Axes.KINDS.get(9);
        Being start = Being.fresh(a);
        assertNotEquals(Value.ONE, Axes.MEETING.meet(Axes.MEETING.meet(start, a).character(), b).character()
                .alike(Axes.MEETING.meet(Axes.MEETING.meet(start, b).character(), a).character()));
    }

    /** What a node rests at changes the phase alone, and the more it is the less one landing turns it. */
    @Test
    void restIsInertia() {
        Being start = Being.fresh(Axes.KINDS.get(0));
        Quaternion n = Axes.KINDS.get(9);
        double before = -1;
        for (int rest = 0; rest < 4; rest++) {
            Being after = new Axes(Value.of(rest)).meet(start, n).character();
            assertEquals(Axes.MEETING.meet(start, n).character().life(), after.life());
            Value alike = start.alike(after);
            double now = alike.a().doubleValue() / alike.c().doubleValue();
            assertTrue(now > before);
            before = now;
        }
    }

    // ------------------------------------------------------------------ what is seen

    @Test
    void landingSettlesANodeAndLookingDoesNot() {
        int open = 0;
        for (int seed = 0; seed < 20; seed++) {
            Walk<At, Being, Quaternion, Value> w = start(seed);
            assertEquals(Optional.of(w.world().tile(w.at())), w.known().settled(w.at()));
            assertEquals(Set.copyOf(BOARD.neighbours(w.at())), w.seen().keySet());
            open += (int) w.seen().keySet().stream().filter(n -> w.known().settled(n).isEmpty()).count();
        }
        assertTrue(open > 0);
    }

    /** Two looks, a turn apart, leave a neighbour's direction open in one sign: at most two answers. */
    @Test
    void waitingOnceLeavesAPair() {
        for (int seed = 0; seed < 20; seed++) {
            Walk<At, Being, Quaternion, Value> w = start(seed).stay();
            for (At n : BOARD.neighbours(w.at())) {
                assertTrue(w.known().at(n).size() <= 2);
            }
            assertEquals(w.known().at(At.of(4, 5)), w.stay().stay().known().at(At.of(4, 5)));
        }
    }

    @Test
    void whatIsKnownIsNeverWrong() {
        Random random = new Random(2);
        for (int seed = 0; seed < 20; seed++) {
            Walk<At, Being, Quaternion, Value> w = start(seed);
            for (int i = 0; i < 40 && !w.over(); i++) {
                w = w.step(any(w.moves(), random));
                for (At n : BOARD.nodes()) {
                    assertTrue(w.known().at(n).contains(w.world().tile(n)));
                }
            }
            assertFalse(w.known().broken());
        }
    }
}
