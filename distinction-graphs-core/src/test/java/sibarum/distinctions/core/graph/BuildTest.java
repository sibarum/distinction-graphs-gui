package sibarum.distinctions.core.graph;

import org.junit.jupiter.api.Test;
import sibarum.distinctions.core.graph.Build.Built;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuildTest {

    private static final Graph NONE = new Graph(List.of(), List.of());

    private static Graph give(Graph g, int place, String value) {
        return g.with(place, p -> p.giving(Value.parse(value)));
    }

    private static String value(Graph g, int place) {
        return Solver.solve(g, Set.of()).value(place).map(Value::toString).orElse("?");
    }

    @Test
    void openingAPlaceByEitherSignMakesItThatClosing() {
        for (Op op : Op.values()) {
            Built one = Build.place(NONE);
            Built opened = Build.open(one.graph(), one.id(), op);
            Distinction d = opened.graph().distinctions().get(0);
            assertEquals(one.id(), d.closing(op).orElseThrow());
            assertEquals(4, opened.graph().places().size());
            Graph g = give(give(opened.graph(), one.id(), op == Op.PLUS ? "5" : "6"), opened.id(), op == Op.PLUS ? "6" : "5");
            assertEquals(Set.of("2", "3"), Set.of(value(g, d.a()), value(g, d.b())));
        }
    }

    /** The golden pair and the unit it is closed with, made by hand from one place. */
    @Test
    void closingAndJoiningConnect() {
        Built sum = Build.place(NONE);
        Built product = Build.open(sum.graph(), sum.id(), Op.PLUS);
        Distinction pair = product.graph().distinctions().get(0);
        Built next = Build.close(give(give(product.graph(), sum.id(), "1"), product.id(), "-1"), pair.a(), sum.id());
        assertEquals("(3 + √5)/2", value(next.graph(), next.graph().distinction(next.id()).sum().orElseThrow()));
        // Said to be one place, two that cannot be are a closing that does not hold.
        Graph joined = Build.join(next.graph(), pair.a(), pair.b()).graph();
        assertTrue(joined.distinctions().get(0).equalSides());
        assertEquals(1, Solver.solve(joined, Set.of()).clashes().size());
    }

    @Test
    void onePlaceTwiceIsAPairWithEqualSides() {
        Built one = Build.place(NONE);
        Built d = Build.close(give(one.graph(), one.id(), "3"), one.id(), one.id());
        assertEquals("6", value(d.graph(), d.graph().distinction(d.id()).sum().orElseThrow()));
        assertEquals("9", value(d.graph(), d.graph().distinction(d.id()).product().orElseThrow()));
    }

    @Test
    void joiningKeepsWhatWasGivenAndRefusesTwoValues() {
        Built a = Build.place(NONE);
        Built b = Build.place(a.graph());
        Graph g = give(b.graph(), b.id(), "7");
        assertEquals(Optional.empty(), Build.apart(g, a.id(), b.id()));
        assertEquals(Value.parse("7"), Build.join(g, a.id(), b.id()).graph().place(a.id()).given());
        assertTrue(Build.apart(give(g, a.id(), "8"), a.id(), b.id()).isPresent());
        assertTrue(Build.apart(give(g, a.id(), "7"), a.id(), b.id()).isEmpty());
        assertTrue(Build.apart(g, a.id(), a.id()).isPresent());
    }

    /** Parted, every use is a place of its own with what was given; nothing names a place twice any more. */
    @Test
    void partingIsJoiningUndone() {
        Built one = Build.place(NONE);
        Built twice = Build.close(give(one.graph(), one.id(), "3"), one.id(), one.id());
        Built more = Build.close(twice.graph(), one.id(), one.id());
        assertEquals(4, Build.uses(more.graph(), one.id()));
        Graph parted = Build.part(more.graph(), one.id());
        assertEquals(more.graph().places().size() + 3, parted.places().size());
        assertTrue(parted.places().stream().allMatch(p -> Build.uses(parted, p.id()) == 1));
        assertEquals(4, parted.places().stream().filter(p -> p.given().equals(Value.parse("3"))).count());
    }

    @Test
    void removingAClosingLeavesTheOtherAndRemovingASideTakesTheDistinction() {
        Built one = Build.place(NONE);
        Built opened = Build.open(one.graph(), one.id(), Op.PLUS);
        Distinction d = opened.graph().distinctions().get(0);
        Graph g = Build.withoutPlace(opened.graph(), opened.id());
        assertTrue(g.distinctions().get(0).product().isEmpty());
        assertEquals(List.of(), Build.withoutPlace(g, one.id()).distinctions());
        assertEquals(List.of(), Build.withoutPlace(opened.graph(), d.a()).distinctions());
        assertEquals(4, Build.withoutDistinction(opened.graph(), d.id()).places().size());
    }

    /** A place closing onto itself: the other side is what changes nothing, and a value that cannot be is a clash. */
    @Test
    void aLoopIsReadLikeAnythingElse() {
        Built a = Build.place(NONE);
        Built b = Build.place(a.graph());
        Built d = Build.close(b.graph(), a.id(), b.id());
        int sum = d.graph().distinction(d.id()).sum().orElseThrow();
        Graph loop = Build.join(d.graph(), a.id(), sum).graph();
        assertEquals("0", value(give(loop, a.id(), "5"), b.id()));
        assertEquals(1, Solver.solve(give(give(loop, a.id(), "5"), b.id(), "1"), Set.of()).clashes().size());
        assertEquals("?", value(give(loop, b.id(), "0"), a.id()));
    }

    /** What is new covers nothing, while there is room, and has a name of its own. */
    @Test
    void whatIsNewIsPutInTheClear() {
        Graph g = NONE;
        for (int i = 0; i < 12; i++) {
            g = Build.place(g).graph();
        }
        for (Place p : g.places()) {
            for (Place q : g.places()) {
                assertTrue(p == q || Math.abs(p.x() - q.x()) > .17 || Math.abs(p.y() - q.y()) > .13, p + " covers " + q);
            }
        }
        for (int i = 0; i < 24; i++) {
            g = Build.place(g).graph();
        }
        assertEquals(36, g.places().stream().map(Place::label).distinct().count());
        assertTrue(g.places().stream().allMatch(p -> p.x() > .1 && p.x() < .9 && p.y() > .1 && p.y() < .9));
    }

    /** Built up from one place, no joint is ever under a card, and no card under another, while there is room. */
    @Test
    void whatIsBuiltCanBeSeen() {
        Built one = Build.place(NONE);
        for (Op op : Op.values()) {
            Built opened = Build.open(one.graph(), one.id(), op);
            seen(opened.graph());
            Distinction d = opened.graph().distinctions().get(0);
            seen(Build.close(opened.graph(), d.a(), one.id()).graph());
            seen(Build.close(opened.graph(), d.a(), d.b()).graph());
            seen(Build.close(opened.graph(), d.a(), d.a()).graph());
            Graph twice = Build.open(opened.graph(), d.b(), op).graph();
            seen(twice);
            seen(Build.part(Build.join(twice, d.a(), one.id()).graph(), d.a()));
        }
    }

    private static void seen(Graph g) {
        for (Place p : g.places()) {
            for (Distinction d : g.distinctions()) {
                float[] at = Spots.middle(d, q -> new float[] {g.place(q).x(), g.place(q).y()});
                assertTrue(Math.abs(at[0] - p.x()) > .095 || Math.abs(at[1] - p.y()) > .075, d + " is under " + p + " in " + g);
            }
            for (Place q : g.places()) {
                assertTrue(p == q || Math.abs(p.x() - q.x()) > .17 || Math.abs(p.y() - q.y()) > .13, p + " covers " + q);
            }
        }
    }
}
