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
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.BoardMessages.Give;
import sibarum.distinctions.core.BoardMessages.LaidOut;
import sibarum.distinctions.core.BoardMessages.Moved;
import sibarum.distinctions.core.BoardMessages.Open;
import sibarum.distinctions.core.BoardMessages.Pick;
import sibarum.distinctions.core.EditMessages.AddPlace;
import sibarum.distinctions.core.EditMessages.ClearLoose;
import sibarum.distinctions.core.EditMessages.NewGraph;
import sibarum.distinctions.core.EditMessages.OpenPair;
import sibarum.distinctions.core.EditMessages.Part;
import sibarum.distinctions.core.EditMessages.Redo;
import sibarum.distinctions.core.EditMessages.Remove;
import sibarum.distinctions.core.EditMessages.Rename;
import sibarum.distinctions.core.EditMessages.Undo;
import sibarum.distinctions.core.EditMessages.With;
import sibarum.distinctions.core.KeepMessages.Keep;
import sibarum.distinctions.core.KeepMessages.Kept;
import sibarum.distinctions.core.KeepMessages.Recalled;
import sibarum.distinctions.core.graph.Build;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Op;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Making graphs, taking it back, and keeping them: the controller alone, its writes answered by hand. */
class EditTest {

    private static final Topic<Open> OPEN = Topic.edge(Open.class);
    private static final Topic<Pick> PICK = Topic.edge(Pick.class);
    private static final Topic<Give> GIVE = Topic.edge(Give.class);
    private static final Topic<NewGraph> NEW = Topic.edge(NewGraph.class);
    private static final Topic<AddPlace> ADD = Topic.edge(AddPlace.class);
    private static final Topic<OpenPair> PAIR = Topic.edge(OpenPair.class);
    private static final Topic<With> WITH = Topic.edge(With.class);
    private static final Topic<Part> PART = Topic.edge(Part.class);
    private static final Topic<Rename> RENAME = Topic.edge(Rename.class);
    private static final Topic<Remove> REMOVE = Topic.edge(Remove.class);
    private static final Topic<Undo> UNDO = Topic.edge(Undo.class);
    private static final Topic<Redo> REDO = Topic.edge(Redo.class);
    private static final Topic<Moved> MOVED = Topic.edge(Moved.class);
    private static final Topic<ClearLoose> LOOSE = Topic.edge(ClearLoose.class);

    private Fatal previous;
    private Atchung bus;
    private Tick tick;
    private final List<Board> boards = new ArrayList<>();
    private final List<Keep> keeps = new ArrayList<>();

    @BeforeEach
    void build() {
        previous = Atchung.fatal();
        Atchung.onFatal(Fatal.THROW);
        bus = Atchung.create();
        tick = bus.tick(null).alarm(new HandClock(bus)).whenOverdue(Tick.Overdue.FAIL);
        Ledger.Builder<Explorer.State> b = Ledger.of(Explorer.State.INITIAL);
        b.on(OPEN, b.step("open", Explorer::open)).on(PICK, b.step("pick", Explorer::pick))
                .on(GIVE, b.step("give", Explorer::give)).on(NEW, b.step("new", Explorer::newGraph))
                .on(ADD, b.step("add", Explorer::addPlace)).on(PAIR, b.step("pair", Explorer::openPair))
                .on(WITH, b.step("with", Explorer::with)).on(PART, b.step("part", Explorer::part))
                .on(RENAME, b.step("rename", Explorer::rename)).on(REMOVE, b.step("remove", Explorer::remove))
                .on(UNDO, b.step("undo", Explorer::undo)).on(REDO, b.step("redo", Explorer::redo))
                .on(LOOSE, b.step("loose", Explorer::clearLoose)).on(MOVED, b.step("moved", Explorer::moved)).on(BoardMessages.LAID_OUT_TOPIC, b.step("laidOut", Explorer::laidOut))
                .on(KeepMessages.RECALLED_TOPIC, b.step("recalled", Explorer::recalled));
        new Explorer(tick.inbox("explorer"), b);
        Inbox heard = tick.inbox("heard");
        heard.subscribe(Board.TOPIC, boards::add, 256);
        heard.subscribe(KeepMessages.KEEP_TOPIC, keeps::add, 256);
    }

    @AfterEach
    void restoreTheFatalPolicy() {
        Atchung.onFatal(previous);
    }

    private <T> Board tell(Topic<T> topic, T message) {
        bus.publish(topic, message);
        tick.run(System.nanoTime() + 60_000_000_000L);
        return boards.get(boards.size() - 1);
    }

    private Board start() {
        return tell(KeepMessages.RECALLED_TOPIC, new Recalled("", List.of(), 0, List.of()));
    }

    private Board pick(int place) {
        return tell(PICK, new Pick(Picked.place(place)));
    }

    private void written() {
        tell(KeepMessages.KEPT_TOPIC, new Kept(Set.of(), ""));
    }

    /** From nothing to the golden pair, as a person would make it: a place, opened, and two values. */
    @Test
    void aGraphIsMadeFromOnePlace() {
        start();
        Board b = tell(NEW, new NewGraph());
        assertEquals("mine-1", b.key());
        assertEquals("My graph", b.name());
        assertTrue(b.picked().isPlace(), "ready to be given a value");
        tell(GIVE, new Give("1"));
        b = tell(PAIR, new OpenPair(Op.PLUS));
        assertEquals("1 given, 3 open", b.summary());
        assertEquals(Picked.place(0), b.picked(), "still the place that was opened");
        pick(3);
        b = tell(GIVE, new Give("-1"));
        assertEquals("2 given, 2 either way", b.summary());
        assertEquals(List.of(new Board.Own("mine-1", "My graph")), b.own());
        assertEquals("My graph 2", tell(NEW, new NewGraph()).name());
    }

    /** Pressing a button again and again does not run away: a place opens once by each operation. */
    @Test
    void openingAgainMakesNothingMore() {
        start();
        tell(NEW, new NewGraph());
        tell(PAIR, new OpenPair(Op.PLUS));
        Board b = tell(PAIR, new OpenPair(Op.PLUS));
        assertTrue(b.alert());
        assertEquals("a is already open by +, into b and c.", b.message());
        assertEquals(OptionalInt.of(0), b.pointed());
        assertEquals(OptionalInt.empty(), pick(0).pointed(), "said once");
        assertEquals(4, b.graph().places().size());
        tell(PAIR, new OpenPair(Op.TIMES));
        assertEquals(7, tell(PAIR, new OpenPair(Op.TIMES)).graph().places().size());
    }

    /** What came of clicking about goes in one step and comes back in one; what was given a value stays. */
    @Test
    void looseEndsAreClearedAndComeBack() {
        start();
        assertFalse(boards.get(boards.size() - 1).beginning(), "an example");
        Board b = tell(NEW, new NewGraph());
        assertTrue(b.beginning());
        assertFalse(b.loose(), "it is all there is");
        assertTrue(tell(LOOSE, new ClearLoose()).alert());
        assertFalse(tell(GIVE, new Give("1")).beginning());
        tell(PAIR, new OpenPair(Op.PLUS));
        Graph wanted = tell(ADD, new AddPlace()).graph();
        wanted = Build.withoutPlace(wanted, 4);
        Sheet before = tell(PAIR, new OpenPair(Op.TIMES)).sheet();
        assertTrue(boards.get(boards.size() - 1).loose());
        b = tell(LOOSE, new ClearLoose());
        assertEquals("Cleared 4 loose places.", b.message());
        assertEquals(4, b.graph().places().size());
        assertEquals(wanted.distinctions(), b.graph().distinctions());
        assertEquals(Picked.NOTHING, b.picked(), "what was picked went");
        assertFalse(b.loose());
        assertEquals(before, tell(UNDO, new Undo()).sheet());
    }

    /** What rests on nothing is about what it is connected to, and what is connected to nothing fades nothing. */
    @Test
    void aPlaceThatRestsOnNothingLightsWhatIsAroundIt() {
        start();
        assertFalse(tell(NEW, new NewGraph()).fades());
        Board b = tell(PAIR, new OpenPair(Op.PLUS));
        assertTrue(b.fades());
        assertEquals(Set.of(0, 1, 2, 3), b.litPlaces());
        assertTrue(b.wires().stream().allMatch(b::lit));
        assertEquals(List.of(), Explain.steps(b), "it is not reached from any of them");
        assertEquals(Set.of(0, 1, 2, 3), tell(GIVE, new Give("1")).litPlaces(), "given, the same");
        assertFalse(tell(ADD, new AddPlace()).fades());
    }

    /** A place put down by hand stays through what is built around it, and one undo takes back all that a change moved. */
    @Test
    void whatIsPlacedByHandStaysUntilItIsAllLaidOutAfresh() {
        start();
        tell(NEW, new NewGraph());
        tell(PAIR, new OpenPair(Op.PLUS));
        Board b = tell(MOVED, new Moved(2, new At(.5f, .3f)));
        assertTrue(b.graph().place(2).placed());
        assertFalse(b.graph().place(1).placed());
        Sheet before = b.sheet();
        b = tell(PAIR, new OpenPair(Op.TIMES));
        assertEquals(before.graph().place(2), b.graph().place(2));
        assertEquals(before, tell(UNDO, new Undo()).sheet());
        b = tell(BoardMessages.LAID_OUT_TOPIC, new LaidOut("mine-1", Map.of(2, new At(.4f, .4f))));
        assertFalse(b.graph().place(2).placed(), "for the layout to move again");
    }

    /** Looking at an example, values and all, makes nothing. A change to what is in it makes a copy, and it stays. */
    @Test
    void anExampleIsCopiedByTheFirstChangeToWhatIsInIt() {
        start();
        tell(OPEN, new Open("closing"));
        pick(0);
        assertEquals("closing", tell(GIVE, new Give("9")).key());
        assertEquals(List.of(), boards.get(boards.size() - 1).own());
        Board b = tell(PAIR, new OpenPair(Op.TIMES));
        assertEquals("mine-1", b.key());
        assertEquals("Closing a pair 2", b.name());
        assertEquals("9", b.value(0), "as it was when it was changed");
        assertEquals("Began as Closing a pair.", b.about());
        assertEquals(7, b.graph().places().size());
        assertEquals(Examples.of("closing").graph(), tell(OPEN, new Open("closing")).graph());
        assertEquals(7, tell(OPEN, new Open("mine-1")).graph().places().size());
    }

    @Test
    void theNextPlacePickedIsTheOtherSide() {
        start();
        tell(OPEN, new Open("closing"));
        pick(0);
        Board b = tell(WITH, new With(Joining.How.CLOSE));
        assertEquals(Joining.How.CLOSE.prompt(), Explain.standing(b));
        b = pick(2);
        assertTrue(b.picked().isDistinction());
        assertTrue(b.joining().isEmpty());
        assertEquals("10", b.value(b.graph().distinction(b.picked().id()).sum().orElseThrow()), "3 and the sum, 7");
        // And with anything that is not a place, it stops and nothing is made.
        pick(0);
        tell(WITH, new With(Joining.How.JOIN));
        Graph before = b.graph();
        b = tell(PICK, new Pick(Picked.NOTHING));
        assertEquals(before, b.graph());
        assertEquals(Picked.place(0), b.picked());
        assertTrue(b.joining().isEmpty());
    }

    /** Two given different values cannot be one place: said, and still waiting for one that can. */
    @Test
    void joiningRefusesAndThenJoinsAndPartsAgain() {
        start();
        tell(OPEN, new Open("closing"));
        pick(0);
        tell(WITH, new With(Joining.How.JOIN));
        Board b = pick(1);
        assertTrue(b.alert());
        assertTrue(b.joining().isPresent());
        b = pick(3);
        assertEquals(3, b.graph().places().size());
        assertTrue(b.parts());
        b = tell(PART, new Part());
        assertEquals(4, b.graph().places().size());
        assertEquals("Parted a and product again.", b.message());
        assertEquals(Examples.of("closing").sheet().graph().distinctions(), b.graph().distinctions());
        assertFalse(b.parts());
        assertTrue(tell(PART, new Part()).alert());
    }

    @Test
    void everyChangeIsUndoneAndRedone() {
        start();
        tell(NEW, new NewGraph());
        List<Sheet> seen = new ArrayList<>(List.of(boards.get(boards.size() - 1).sheet()));
        seen.add(tell(GIVE, new Give("6")).sheet());
        seen.add(tell(PAIR, new OpenPair(Op.TIMES)).sheet());
        seen.add(tell(GIVE, new Give("5")).sheet());
        seen.add(tell(RENAME, new Rename("total")).sheet());
        seen.add(tell(ADD, new AddPlace()).sheet());
        seen.add(tell(REMOVE, new Remove()).sheet());
        for (int i = seen.size() - 2; i >= 0; i--) {
            assertEquals(seen.get(i), tell(UNDO, new Undo()).sheet());
        }
        assertTrue(tell(UNDO, new Undo()).alert());
        for (int i = 1; i < seen.size(); i++) {
            assertEquals(seen.get(i), tell(REDO, new Redo()).sheet());
        }
        assertTrue(tell(REDO, new Redo()).alert());
        tell(UNDO, new Undo());
        assertEquals(0, tell(ADD, new AddPlace()).undo().next(), "something new is done, so there is nothing to redo");
    }

    /** What is picked goes with what undo takes away, and the board can still be asked everything. */
    @Test
    void undoingWhatIsPickedPicksNothing() {
        start();
        tell(NEW, new NewGraph());
        Board b = tell(ADD, new AddPlace());
        assertEquals(1, b.picked().id());
        b = tell(UNDO, new Undo());
        assertEquals(Picked.NOTHING, b.picked());
        assertFalse(Explain.standing(b).isEmpty());
    }

    @Test
    void whatIsPickedIsRenamedOrElseTheGraph() {
        start();
        tell(OPEN, new Open("root"));
        pick(0);
        assertEquals("r", tell(RENAME, new Rename(" r ")).graph().place(0).label());
        tell(PICK, new Pick(Picked.NOTHING));
        assertEquals("Roots", tell(RENAME, new Rename("Roots")).name());
        assertTrue(tell(RENAME, new Rename(" ")).alert());
        assertTrue(tell(RENAME, new Rename("x".repeat(61))).alert());
        assertEquals("Roots", boards.get(boards.size() - 1).own().get(0).name());
    }

    /** One write out at a time, and what changed meanwhile is in the next: jobs keep no order. */
    @Test
    void changesWhileAWriteIsOutGoInTheNext() {
        start();
        assertEquals(List.of(new Keep("foundation", List.of(), Set.of())), keeps);
        tell(NEW, new NewGraph());
        tell(GIVE, new Give("1"));
        Sheet last = tell(ADD, new AddPlace()).sheet();
        assertEquals(1, keeps.size());
        written();
        assertEquals(new Keep("mine-1", List.of(last), Set.of()), keeps.get(1));
        written();
        assertEquals(2, keeps.size(), "nothing more to say");
        pick(0);
        assertEquals(2, keeps.size(), "a pick is not a change");
    }

    @Test
    void aWriteThatFailedIsSaidAndTriedAgainWithTheNextChange() {
        start();
        written();
        tell(NEW, new NewGraph());
        int before = keeps.size();
        Board b = tell(KeepMessages.KEPT_TOPIC, new Kept(Set.of("mine-1"), "Could not save My graph: full"));
        assertTrue(b.alert());
        assertEquals(before, keeps.size(), "not again at once");
        pick(0);
        assertEquals(before + 1, keeps.size());
        assertEquals("mine-1", keeps.get(before).changed().get(0).key());
    }

    @Test
    void whatWasOpenLastIsOpenedAndTheNextNumberIsFree() {
        Sheet mine = Examples.of("golden").sheet().keyed("mine-3").named("Golden pair 2");
        Board b = tell(KeepMessages.RECALLED_TOPIC, new Recalled("mine-3", List.of(mine), 8, List.of("mine-8.graph.txt")));
        assertEquals("mine-3", b.key());
        assertTrue(b.alert(), "one could not be read");
        assertEquals("mine-9", tell(NEW, new NewGraph()).key());
    }

    /** An example is not there to be lost. That losing one of their own is asked is {@code ViewTest}'s: it holds a flow's run. */
    @Test
    void anExampleIsNotRemoved() {
        start();
        assertTrue(tell(REMOVE, new Remove()).alert());
    }
}
