package sibarum.distinctions.core.graph;

import org.junit.jupiter.api.Test;
import sibarum.distinctions.core.graph.Build.Built;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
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

    /** Edge case 21: what one of the two was given goes back to that one, and to no other. */
    @Test
    void whatWasGivenGoesBackWhereItCameFrom() {
        for (boolean first : List.of(true, false)) {
            Built a = Build.place(NONE);
            Built b = Build.place(a.graph());
            Graph g = give(b.graph(), first ? a.id() : b.id(), "3");
            Graph joined = Build.join(g, a.id(), b.id()).graph();
            assertEquals(Value.parse("3"), joined.place(a.id()).given());
            assertEquals(g, Build.part(joined, a.id()));
            // Said of the one place there was, so it stays there.
            Graph since = Build.part(give(joined, a.id(), "4"), a.id());
            assertEquals(Value.parse("4"), since.place(a.id()).given());
            assertEquals(Optional.empty(), since.place(b.id()).given());
            Graph gone = Build.part(joined.with(a.id(), p -> p.giving(Optional.empty())), a.id());
            assertTrue(gone.places().stream().allMatch(p -> p.given().isEmpty()));
        }
    }

    /** Joined and parted is the graph there was, down to where each card is when they were put there by hand, whatever was joined before. */
    @Test
    void joinedAndPartedIsTheSameGraph() {
        int tried = 0;
        for (int seed = 0; seed < 40; seed++) {
            Graph g = held(random(new Random(seed), 8));
            for (Place a : g.places()) {
                for (Place b : g.places()) {
                    if (Build.apart(g, a.id(), b.id()).isEmpty()) {
                        Graph back = Build.part(Build.join(g, a.id(), b.id()).graph(), a.id());
                        assertEquals(places(g), places(back), "seed " + seed + ", " + a.label() + " and " + b.label());
                        assertEquals(g.distinctions(), back.distinctions());
                        tried++;
                    }
                }
            }
        }
        assertTrue(tried > 1000, tried + " tried");
    }

    /** The last to be joined is the first to be parted, down to the first graph, whatever was joined with what. */
    @Test
    void everyJoinIsPartedInTurn() {
        for (int seed = 0; seed < 40; seed++) {
            Random r = new Random(seed);
            List<Graph> before = new ArrayList<>();
            List<Integer> stayed = new ArrayList<>();
            Graph g = held(random(r, 6));
            for (int i = 0; i < 5; i++) {
                int a = g.places().get(r.nextInt(g.places().size())).id();
                int b = g.places().get(r.nextInt(g.places().size())).id();
                if (Build.apart(g, a, b).isEmpty()) {
                    before.add(g);
                    stayed.add(a);
                    g = Build.join(g, a, b).graph();
                }
            }
            for (int i = before.size() - 1; i >= 0; i--) {
                g = Build.part(g, stayed.get(i));
                assertEquals(places(before.get(i)), places(g), "seed " + seed);
                assertEquals(before.get(i).distinctions(), g.distinctions());
            }
        }
    }

    /** A distinction removed since does not come back, nor does a new one with its number go where the old one did. */
    @Test
    void partingKeepsWhatWasDoneSince() {
        Built a = Build.place(NONE);
        Built b = Build.place(a.graph());
        Built d = Build.close(b.graph(), b.id(), b.id());
        Graph joined = Build.withoutDistinction(Build.join(d.graph(), a.id(), b.id()).graph(), d.id());
        Built later = Build.close(joined, a.id(), a.id());
        assertEquals(d.id(), later.id());
        Graph parted = Build.part(later.graph(), a.id());
        assertEquals(a.id(), parted.distinction(later.id()).a());
        assertEquals(0, Build.uses(parted, b.id()));
        // One added since stays too, and what took the number and the letter meanwhile keeps them.
        Graph loose = Build.join(b.graph(), a.id(), b.id()).graph();
        Built other = Build.place(loose);
        assertEquals(b.id(), other.id());
        Graph three = Build.part(other.graph(), a.id());
        assertEquals(3, three.places().stream().map(Place::label).distinct().count());
        assertEquals(3, three.places().size());
    }

    /** The places of a graph, in no order. */
    private static Map<Integer, Place> places(Graph g) {
        Map<Integer, Place> out = new HashMap<>();
        g.places().forEach(p -> out.put(p.id(), p));
        return out;
    }

    /** All of it placed by hand, so that nothing is laid out afresh, which is most of the time a join takes. */
    private static Graph held(Graph g) {
        return new Graph(g.places().stream().map(p -> p.placed(true)).toList(), g.distinctions());
    }

    /** A graph made by {@code steps} changes, some of them joins. */
    static Graph random(Random r, int steps) {
        Graph g = Build.place(NONE).graph();
        for (int i = 0; i < steps; i++) {
            int a = g.places().get(r.nextInt(g.places().size())).id();
            int b = g.places().get(r.nextInt(g.places().size())).id();
            g = switch (r.nextInt(5)) {
                case 0 -> Build.place(g).graph();
                case 1 -> Build.close(g, a, b).graph();
                case 2 -> Build.open(g, a, r.nextBoolean() ? Op.PLUS : Op.TIMES).graph();
                case 3 -> give(g, a, String.valueOf(r.nextInt(3)));
                default -> Build.apart(g, a, b).isEmpty() ? Build.join(g, a, b).graph() : g;
            };
        }
        return g;
    }

    /** Shared and never joined, every use is a place of its own with what was given; nothing names a place twice any more. */
    @Test
    void partingASharedPlaceGivesEveryUseItsOwn() {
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

    /** A pair goes when nothing in it has a value or a name; what is given, named, or in a pair with either stays. */
    @Test
    void looseEndsAreWhatSaysNothingAndWasNeverNamed() {
        Graph pair = Build.open(Build.place(NONE).graph(), 0, Op.PLUS).graph();
        Graph more = Build.place(Build.open(pair, 1, Op.TIMES).graph()).graph();
        assertEquals(List.of(more.place(0)), Build.withoutLoose(more, Set.of()).places(), "never nothing at all");
        assertEquals(Set.of(0, 1, 2, 3), ids(Build.withoutLoose(more, Set.of(0))));
        assertEquals(Set.of(0, 1, 2, 3), ids(Build.withoutLoose(more.with(3, p -> p.called("total")), Set.of())));
        assertEquals(ids(more).size() - 1, ids(Build.withoutLoose(more, Set.of(1))).size(), "both pairs have it, the last place has neither");
        assertEquals(pair, Build.withoutLoose(pair, Set.of(2)));
    }

    private static Set<Integer> ids(Graph g) {
        return g.places().stream().map(Place::id).collect(java.util.stream.Collectors.toSet());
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

    /** What is in the way moves over, unless the person put it there; and nothing moves when nothing is in the way. */
    @Test
    void onlyWhatIsInTheWayMovesAndNeverWhatWasPlaced() {
        Graph clear = Build.open(Build.place(NONE).graph(), 0, Op.PLUS).graph();
        assertEquals(0, Clear.trouble(clear));
        assertEquals(clear, Clear.clear(clear));
        // A loose place, put right on the joint.
        float[] joint = Spots.middle(clear.distinctions().get(0), p -> new float[] {clear.place(p).x(), clear.place(p).y()});
        Built loose = Build.place(clear);
        Graph covered = loose.graph().with(loose.id(), p -> p.at(joint[0], joint[1]));
        Graph moved = Clear.clear(covered);
        assertEquals(0, Clear.trouble(moved));
        Graph held = covered;
        for (Place p : covered.places()) {
            held = held.with(p.id(), q -> q.placed(true));
        }
        assertEquals(held, Clear.clear(held), "all of it placed by hand, so all of it stays");
        Graph one = Clear.clear(covered.with(loose.id(), p -> p.placed(true)));
        assertEquals(joint[0], one.place(loose.id()).x());
        assertTrue(Clear.trouble(one) < Clear.trouble(covered), "the others make way for it");
    }

    /**
     * The clicks that used to make a tangle: whatever is opened next, no wire crosses another or runs over a card or
     * another pair's joint. The least of those is 2; under it, two things are only closer than they might be.
     */
    @Test
    void openingAnythingAnywhereStaysReadable() {
        Graph g = Build.open(Build.open(Build.place(NONE).graph(), 0, Op.PLUS).graph(), 0, Op.TIMES).graph();
        assertTrue(Clear.trouble(g) < 2);
        Built loose = Build.place(Build.place(g).graph());
        assertTrue(Clear.trouble(Build.open(loose.graph(), loose.id(), Op.PLUS).graph()) < 2);
        for (Place p : g.places()) {
            for (Op op : Op.values()) {
                Graph more = Build.open(g, p.id(), op).graph();
                assertTrue(Clear.trouble(more) < 2, p.label() + " by " + op.sign() + ": " + Clear.trouble(more));
            }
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
