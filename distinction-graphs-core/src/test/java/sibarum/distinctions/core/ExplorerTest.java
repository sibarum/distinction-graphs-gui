package sibarum.distinctions.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sibarum.atchung.Atchung;
import sibarum.atchung.Fatal;
import sibarum.atchung.HandClock;
import sibarum.atchung.Inbox;
import sibarum.atchung.Ledger;
import sibarum.atchung.Tick;
import sibarum.atchung.Topic;
import sibarum.distinctions.core.Board.Leg;
import sibarum.distinctions.core.Board.Standing;
import sibarum.distinctions.core.Board.Way;
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.BoardMessages.Exchange;
import sibarum.distinctions.core.BoardMessages.Give;
import sibarum.distinctions.core.BoardMessages.LaidOut;
import sibarum.distinctions.core.BoardMessages.Layout;
import sibarum.distinctions.core.BoardMessages.LetGo;
import sibarum.distinctions.core.BoardMessages.Moved;
import sibarum.distinctions.core.BoardMessages.Open;
import sibarum.distinctions.core.BoardMessages.Pick;
import sibarum.distinctions.core.KeepMessages.Recalled;
import sibarum.distinctions.core.graph.Solver;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The controller alone: no window. The flows' steps are declared here, each on a topic of the test's own. */
class ExplorerTest {

    private static final Topic<Open> OPEN = Topic.edge(Open.class);
    private static final Topic<Pick> PICK = Topic.edge(Pick.class);
    private static final Topic<Give> GIVE = Topic.edge(Give.class);
    private static final Topic<LetGo> LET_GO = Topic.edge(LetGo.class);
    private static final Topic<Exchange> EXCHANGE = Topic.edge(Exchange.class);
    private static final Topic<Moved> MOVED = Topic.edge(Moved.class);

    private Fatal previous;
    private Atchung bus;
    private Tick tick;
    private final List<Board> boards = new ArrayList<>();

    @BeforeEach
    void build() {
        previous = Atchung.fatal();
        Atchung.onFatal(Fatal.THROW);
        bus = Atchung.create();
        tick = bus.tick(null).alarm(new HandClock(bus)).whenOverdue(Tick.Overdue.FAIL);
        Ledger.Builder<Explorer.State> b = Ledger.of(Explorer.State.INITIAL);
        b.on(OPEN, b.step("flow.open", Explorer::open)).on(PICK, b.step("flow.pick", Explorer::pick))
                .on(GIVE, b.step("flow.give", Explorer::give)).on(LET_GO, b.step("flow.letGo", Explorer::letGo))
                .on(EXCHANGE, b.step("flow.exchange", Explorer::exchange))
                .on(MOVED, b.step("flow.moved", Explorer::moved))
                .on(BoardMessages.LAID_OUT_TOPIC, b.step("flow.laidOut", Explorer::laidOut))
                .on(KeepMessages.RECALLED_TOPIC, b.step("flow.recalled", Explorer::recalled));
        new Explorer(tick.inbox("explorer"), b);
        Inbox heard = tick.inbox("heard");
        heard.subscribe(Board.TOPIC, boards::add, 256);
    }

    @AfterEach
    void restoreTheFatalPolicy() {
        Atchung.onFatal(previous);
    }

    /** Publish, run, and give what the view would now show. */
    private <T> Board tell(Topic<T> topic, T message) {
        bus.publish(topic, message);
        tick.run(System.nanoTime() + 60_000_000_000L);
        return boards.get(boards.size() - 1);
    }

    private Board open(String example) {
        return tell(OPEN, new Open(example));
    }

    private Board pick(int place) {
        return tell(PICK, new Pick(Picked.place(place)));
    }

    private static String standings(Board b) {
        return String.join(" ", b.graph().places().stream().map(p -> b.standing(p.id()).name()).toList());
    }

    @Test
    void withNothingKeptTheFirstExampleIsShown() {
        Board b = tell(KeepMessages.RECALLED_TOPIC, new Recalled("", List.of(), 0, List.of()));
        assertEquals("foundation", b.key());
        assertEquals("EITHER EITHER GIVEN GIVEN", standings(b));
    }

    /** What the user asked to see: which values are given and which are computed, swapping as they are given and let go. */
    @Test
    void givingAndLettingGoTurnsADistinctionRound() {
        assertEquals("GIVEN GIVEN COMPUTED COMPUTED", standings(open("closing")));
        pick(1);
        assertEquals("GIVEN OPEN OPEN OPEN", standings(tell(LET_GO, new LetGo())));
        pick(2);
        Board b = tell(GIVE, new Give("10"));
        assertEquals("GIVEN COMPUTED GIVEN COMPUTED", standings(b));
        assertEquals("7", b.value(1));
        assertEquals("21", b.value(3));
        assertEquals("GIVEN OPEN OPEN OPEN", standings(tell(GIVE, new Give(" "))));
    }

    /** Whatever is pointed at, everything that hangs on the same choice is said the other way, and nothing else. */
    @Test
    void theOtherWayIsWhatExchangingWouldSay() {
        Sheet golden = Examples.of("golden").sheet();
        Board b = board(golden);
        Map<Integer, String> other = b.otherWay(Picked.place(5));
        assertEquals("(3 - √5)/2", other.get(5));
        assertEquals(b.solution().varying(), other.keySet());
        int pair = b.solution().choices().iterator().next();
        assertEquals(other, b.otherWay(Picked.distinction(pair)));
        Board turned = board(golden.withExchanged(Set.of(pair)));
        other.forEach((place, value) -> assertEquals(value, turned.value(place)));
        assertEquals(Map.of(), b.otherWay(Picked.place(2)), "given");
        assertEquals(Map.of(), b.otherWay(Picked.NOTHING));
    }

    private static Board board(Sheet s) {
        return new Board(s, Solver.solve(s.graph(), s.exchanged()), Picked.NOTHING, "", false, OptionalInt.empty(),
                Optional.empty(), List.of(), new Board.Undoable(0, 0, 0, 0));
    }

    /** The solver reads one distinction at a time, so open is what it did not reach, never that nothing settles it. */
    @Test
    void anOpenPlaceIsNotSaidToBeUnsettled() {
        open("closing");
        pick(1);
        assertEquals("Open: no single move reaches this. The graph as a whole may still settle it, or rule it out.",
                Explain.standing(tell(LET_GO, new LetGo())));
    }

    @Test
    void whatDoesNotReadAsAValueChangesNothingAndSaysSo() {
        open("closing");
        assertTrue(tell(GIVE, new Give("9")).alert(), "nothing is picked");
        pick(0);
        Board b = tell(GIVE, new Give("three"));
        assertTrue(b.alert());
        assertEquals("3", b.value(0));
        assertFalse(tell(GIVE, new Give("9")).alert());
    }

    @Test
    void exchangingIsAskedOfTheNearestPairAndIsItsOwnUndo() {
        open("golden");
        assertTrue(pick(4).exchangeable().isEmpty(), "a given place has no pair");
        Board before = pick(5);
        assertEquals("(3 + √5)/2", before.value(5));
        assertEquals("(3 - √5)/2", tell(EXCHANGE, new Exchange()).value(5));
        assertEquals(before.value(5), tell(EXCHANGE, new Exchange()).value(5));
        open("shared");
        pick(1);
        assertTrue(tell(EXCHANGE, new Exchange()).alert(), "only one way round fits");
    }

    /** The wires say which way each value went, and turn round with the distinction. */
    @Test
    void wiresSayWhichWayValuesWent() {
        Board b = open("completing");
        assertEquals(List.of(Way.IN, Way.OUT, Way.IN, Way.OUT), b.wires().stream().map(Board.Wire::way).toList());
        Board foundation = open("foundation");
        assertEquals(List.of(Way.OUT, Way.OUT, Way.IN, Way.IN), foundation.wires().stream().map(Board.Wire::way).toList());
        assertEquals(List.of(Leg.SIDE, Leg.SIDE, Leg.PLUS, Leg.TIMES),
                foundation.wires().stream().map(Board.Wire::leg).toList());
    }

    @Test
    void pickingLightsWhatAValueRestsOnAndExplainsIt() {
        open("counting");
        Board b = pick(2);
        assertEquals(Set.of(0, 1, 2), b.litPlaces());
        assertEquals(Set.of(0, 1), b.litDistinctions());
        assertEquals(List.of("unit = 1  (given)", "two = 2  (closing: unit + unit)", "three = 3  (closing: two + unit)"),
                Explain.steps(b));
        assertEquals("Computed, and it could be nothing else.", Explain.standing(b));
    }

    @Test
    void onlyTheClosingThatDoesNotHoldIsMarked() {
        open("clash");
        Board b = pick(2);
        assertTrue(b.clashes(2));
        assertFalse(b.clashes(4));
        assertEquals(Set.of(0, 1, 2), b.litPlaces(), "what says otherwise is part of the answer");
        assertTrue(b.wires().stream().filter(w -> w.distinction() == 0).allMatch(b::lit));
        assertTrue(b.wires().stream().filter(w -> w.distinction() == 1).noneMatch(b::lit));
        assertEquals("14", b.value(4));
        assertEquals("{a, b} closes to 4 by +, not 5.", Explain.standing(b));
        assertEquals("4 given, 1 computed, 1 closing does not hold", b.summary());
    }

    /** Every example says what its words claim, and every place of it can be picked and explained. */
    @Test
    void everyExampleReadsAndExplainsItself() {
        for (Examples.Example e : Examples.ALL) {
            Board b = open(e.key());
            assertEquals(e.key(), b.key());
            assertEquals(e.key().equals("clash") ? 1 : 0, b.solution().clashes().size(), e.key());
            assertTrue(b.solution().beyond().isEmpty() && b.solution().whole(), e.key());
            for (var p : e.graph().places()) {
                assertTrue(b.standing(p.id()) != Standing.OPEN, e.key() + " leaves " + p.label() + " open");
                assertFalse(Explain.steps(pick(p.id())).isEmpty());
            }
            for (var d : e.graph().distinctions()) {
                Board at = tell(PICK, new Pick(Picked.distinction(d.id())));
                assertFalse(Explain.standing(at).isEmpty());
                assertFalse(Explain.steps(at).isEmpty());
            }
        }
    }

    /** The four from cott-lean's Logs, Spiral, Grids and Loops: what their words claim, value by value. */
    @Test
    void theExamplesFromTheLeanSayWhatItProves() {
        assertEquals(List.of("2", "4", "8", "1", "2", "3"), values("logarithm"));
        pick(0);
        assertEquals(List.of("3", "9", "27", "1", "2", "3"), values(tell(GIVE, new Give("3"))));
        assertEquals(List.of("i", "-i", "0", "1", "1 + i", "2i", "-4", "16"), values("turn"));
        assertEquals(List.of("1", "3", "2", "-1", "-3", "-2"), values("hexagon"));
        assertEquals(List.of("1/2", "1", "1/2", "0"), values("liar"));
    }

    private List<String> values(String example) {
        return values(open(example));
    }

    private static List<String> values(Board b) {
        return b.graph().places().stream().map(p -> b.value(p.id())).toList();
    }

    @Test
    void aLayoutForAnExampleNoLongerOpenIsDropped() {
        open("closing");
        Board b = tell(MOVED, new Moved(0, new At(.4f, .6f)));
        assertEquals(.4f, b.graph().place(0).x());
        int shown = boards.size();
        tell(BoardMessages.LAID_OUT_TOPIC, new LaidOut("golden", Map.of(0, new At(.9f, .9f))));
        assertEquals(shown, boards.size());
        assertEquals(.9f, tell(BoardMessages.LAID_OUT_TOPIC, new LaidOut("closing", Map.of(0, new At(.9f, .9f))))
                .graph().place(0).x());
    }

    /** Laid out, no two places are on top of each other, all are on the canvas, and asking twice gives one answer. */
    @Test
    void arrangingSpreadsEveryExampleOut() {
        for (Examples.Example e : Examples.ALL) {
            // From one heap, the worst start there is.
            var heap = e.graph();
            for (var p : e.graph().places()) {
                heap = heap.with(p.id(), q -> q.at(.5f, .5f));
            }
            LaidOut l = new Arrange().run(new Layout(e.key(), heap));
            assertEquals(l, new Arrange().run(new Layout(e.key(), heap)));
            List<At> at = List.copyOf(l.places().values());
            for (int i = 0; i < at.size(); i++) {
                assertTrue(at.get(i).x() > .1f && at.get(i).x() < .9f && at.get(i).y() > .1f && at.get(i).y() < .9f);
                for (int j = i + 1; j < at.size(); j++) {
                    double far = Math.hypot(at.get(i).x() - at.get(j).x(), at.get(i).y() - at.get(j).y());
                    assertTrue(far > .12, e.key() + ": " + at.get(i) + " and " + at.get(j));
                }
            }
        }
    }
}
