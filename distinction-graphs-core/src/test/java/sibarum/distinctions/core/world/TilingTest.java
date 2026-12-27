package sibarum.distinctions.core.world;

import org.junit.jupiter.api.Test;
import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Op;
import sibarum.distinctions.core.graph.Place;
import sibarum.distinctions.core.graph.Solution;
import sibarum.distinctions.core.graph.Solver;
import sibarum.distinctions.core.graph.Value;
import sibarum.distinctions.core.world.Grid.At;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TilingTest {

    private static Graph give(Graph g, int place, long value) {
        return g.with(place, p -> p.giving(Optional.of(Value.of(value))));
    }

    private static Solution read(Graph g) {
        return Solver.solve(g, Set.of());
    }

    @Test
    void everyEdgeIsOnePlaceSharedByTheTilesBesideIt() {
        Tiling t = Tiling.of(4, 5, 1);
        assertEquals(20, t.tiles().size());
        assertEquals(2 * 20 + 4 + 5, t.graph().places().size());
        Grid grid = Grid.of(4, 5);
        for (At n : grid.nodes()) {
            assertEquals(4, t.tiles().get(n).places().size());
            for (At to : grid.nodes()) {
                Set<Integer> shared = new HashSet<>(t.tiles().get(n).places());
                shared.retainAll(t.tiles().get(to).places());
                assertEquals(n.equals(to) ? 4 : grid.neighbours(n).contains(to) ? 1 : 0, shared.size());
            }
        }
        assertEquals(t.graph(), Tiling.of(4, 5, 1).graph());
        assertEquals(t.graph().places().size(), t.graph().places().stream().map(p -> List.of(p.x(), p.y())).distinct().count());
    }

    @Test
    void untouchedItSaysNothing() {
        Solution s = read(Tiling.of(4, 4, 1).graph());
        assertEquals(0, s.found().size());
        assertEquals(List.of(), s.clashes());
    }

    /** One value gives nothing more. The closings of one tile give that tile, and nothing past its edges. */
    @Test
    void oneSaysNothingAndTwoSayOneTile() {
        for (int seed = 0; seed < 10; seed++) {
            Tiling t = Tiling.of(4, 4, seed);
            Distinction d = t.tiles().get(At.of(1, 1));
            Graph one = give(t.graph(), d.closing(Op.PLUS).orElseThrow(), 5);
            assertEquals(1, read(one).found().size());
            Solution two = read(give(one, d.closing(Op.TIMES).orElseThrow(), 6));
            assertEquals(d.places(), two.found().keySet());
            assertEquals(Set.of(Value.of(2), Value.of(3)), Set.of(two.value(d.a()).orElseThrow(), two.value(d.b()).orElseThrow()));
            assertEquals(Set.of(d.id()), two.choices());
        }
    }

    /** Every tile around one that is known has one place known already, so one more value is enough for it. */
    @Test
    void besideWhatIsKnownOneIsEnough() {
        int beside = 0;
        for (int seed = 0; seed < 10; seed++) {
            Tiling t = Tiling.of(4, 4, seed);
            Distinction d = t.tiles().get(At.of(1, 1));
            Graph known = give(give(t.graph(), d.a(), 2), d.b(), 3);
            Distinction next = t.tiles().get(At.of(1, 2));
            int open = next.places().stream().filter(p -> !d.places().contains(p)).findFirst().orElseThrow();
            Solution s = read(give(known, open, 7));
            assertTrue(s.found().size() >= 5);
            beside += s.found().keySet().containsAll(next.places()) ? 1 : 0;
        }
        // Not always: a pair can open into a root that the rest cannot be written with.
        assertTrue(beside >= 8, beside + " of 10");
    }
}
