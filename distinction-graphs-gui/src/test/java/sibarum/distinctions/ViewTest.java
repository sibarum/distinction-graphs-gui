package sibarum.distinctions;

import dev.vexelray.framework.core.WindowOpened;
import dev.vexelray.framework.shell.Dialogs;
import dev.vexelray.framework.shell.Frames;
import dev.vexelray.framework.shell.Heard;
import dev.vexelray.framework.shell.Shell;
import dev.vexelray.framework.shell.VexelApplication;
import dev.vexelray.gui.core.Cuts;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Modal;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.runtime.core.Answer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sibarum.distinctions.CanvasMessages.Dragged;
import sibarum.distinctions.CanvasMessages.Dropped;
import sibarum.distinctions.CanvasMessages.Hovered;
import sibarum.distinctions.CanvasMessages.Tapped;
import sibarum.distinctions.core.Board;
import sibarum.distinctions.core.Board.Standing;
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.Examples;
import sibarum.distinctions.core.Picked;


import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The whole application, built headless by the generated wiring and driven by the messages a person's gestures send,
 * each of which starts the flow it would start in the window ({@link ExplorerFlows}). This thread is the GUI thread and
 * runs the frames. The window opening is said by hand: it is what shows the first example.
 */
class ViewTest {

    @TempDir
    Path home;

    private Shell shell;
    private DistinctionGraphsAppWiring wiring;
    private Frames frames;
    /** Every board the explorer sent that a frame saw. */
    private Heard<Board> boards;
    /** What changed on screen in one frame, which every test here then fails on. Do not take this watch out. */
    private Cuts cuts;

    @BeforeEach
    void build() {
        build("foundation");
    }

    private void build(String first) {
        // A home of the test's own: what it makes is kept there, and the person's own graphs are never read or written.
        System.setProperty("distinction-graphs.home", home.toString());
        wiring = new DistinctionGraphsAppWiring();
        shell = VexelApplication.tree(wiring, new String[0]);
        shell.dialogs(new Answering());
        frames = VexelApplication.frames(shell);
        boards = frames.hear(Board.TOPIC);
        cuts = Cuts.watch(shell.gui());
        shell.bus().publish(WindowOpened.TOPIC, new WindowOpened("main"));
        until("the first graph", b -> b.key().equals(first));
    }

    @AfterEach
    void dispose() {
        List<Cuts.Cut> found = cuts.found();
        cuts.close();
        shell.disposer().close();
        assertEquals(List.of(), found, "changed on screen in one frame; keep the node and change it (see cuts)");
    }

    /** Run frames until the newest board is as said, and give it. */
    private Board until(String what, Predicate<Board> holds) {
        frames.until(what, () -> !boards.all().isEmpty() && holds.test(newest()));
        return newest();
    }

    private Board newest() {
        return boards.all().get(boards.all().size() - 1);
    }

    private void press(String landmark) {
        shell.bus().publish(Button.PRESSED, new Button.Pressed("main." + landmark));
    }

    private void open(String example) {
        press(Landmarks.EXAMPLE + example);
        until(example, b -> b.key().equals(example));
    }

    private Board pick(int place) {
        Picked what = Picked.place(place);
        shell.bus().publish(Tapped.TOPIC, new Tapped("main." + Landmarks.of(newest().key(), what), what));
        return until("place " + place + " picked", b -> b.picked().equals(what));
    }

    private void type(String value) {
        shell.bus().publish(TextField.SUBMITTED, new TextField.Submitted("main." + Landmarks.VALUE, value));
    }

    @Test
    void everyFlowStartsOnAWidget() {
        assertEquals(List.of(), frames.unanswered());
    }

    @Test
    void everyExampleOpensAndGlidesIntoPlace() {
        for (Examples.Example e : Examples.ALL) {
            open(e.key());
            frames.until("only this example's cards", () -> wiring.ui().canvas().places().size() == e.graph().places().size()
                    && wiring.ui().canvas().places().keySet().stream().allMatch(n -> n.contains(e.key())));
        }
    }

    /** Give, let go, give the other: the distinction is read the other way round, and the field says what was given. */
    @Test
    void aValueIsGivenAndLetGoFromTheField() {
        open("closing");
        pick(1);
        frames.until("the field to say what was given", () -> wiring.ui().value().text().equals("4"));
        press(Intent.Command.LET_GO.landmark());
        until("b to be open", b -> b.standing(1) == Standing.OPEN);
        frames.until("the field to be empty", () -> wiring.ui().value().text().isEmpty());
        pick(2);
        type("10");
        Board b = until("b to be computed", x -> x.standing(1) == Standing.COMPUTED);
        assertEquals("7", b.value(1));
    }

    @Test
    void whatIsNotAValueIsRefusedAndLeftInTheField() {
        open("closing");
        pick(0);
        frames.until("the field to follow", () -> wiring.ui().value().text().equals("3"));
        wiring.ui().value().text("three");
        type("three");
        until("a refusal", Board::alert);
        frames.step();
        assertEquals("three", wiring.ui().value().text());
    }

    @Test
    void exchangingIsTheButtonsAndTheChords() {
        open("golden");
        pick(0);
        press(Intent.Command.EXCHANGE.landmark());
        until("the smaller side", b -> b.value(0).equals("(1 - √5)/2"));
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.EXCHANGE));
        until("the larger side", b -> b.value(0).equals("(1 + √5)/2"));
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.PICK_NOTHING));
        until("nothing picked", b -> b.picked().equals(Picked.NOTHING));
    }

    /** The card follows while it is held, the explorer hears once, and it stays where it was put. */
    @Test
    void aDraggedPlaceFollowsAndStays() {
        open("closing");
        String card = Landmarks.place("closing", 0);
        frames.until("the card at rest", () -> near(card, .2f, .28f));
        int before = boards.all().size();
        shell.bus().publish(Dragged.TOPIC, new Dragged("main." + card, 0, new At(.4f, .5f)));
        frames.until("the card to follow", () -> near(card, .4f, .5f));
        assertEquals(before, boards.all().size(), "a move is the view's own");
        shell.bus().publish(Dropped.TOPIC, new Dropped("main." + card, 0, new At(.45f, .5f)));
        until("the drop", b -> b.graph().place(0).x() == .45f);
        frames.until("the card where it was dropped", () -> near(card, .45f, .5f));
        // And the run ended with the drop: the next drag is a new one.
        shell.bus().publish(Dragged.TOPIC, new Dragged("main." + card, 0, new At(.3f, .3f)));
        frames.until("the card to follow again", () -> near(card, .3f, .3f));
    }

    private boolean near(String card, float x, float y) {
        At at = wiring.ui().canvas().places().get(card);
        return at != null && Math.abs(at.x() - x) < 1e-3 && Math.abs(at.y() - y) < 1e-3;
    }

    @Test
    void tidyingGoesThroughTheJobAndBack() {
        open("closing");
        press(Landmarks.TIDY);
        Board b = until("the layout", x -> x.message().equals("Laid out afresh."));
        assertFalse(b.graph().equals(Examples.of("closing").graph()));
        assertTrue(b.graph().places().stream().allMatch(p -> p.x() > 0 && p.x() < 1 && p.y() > 0 && p.y() < 1));
    }

    /** A newer board cuts the glide to the one before: pressed faster than it glides, the last one pressed is shown. */
    @Test
    void openingFasterThanItGlidesEndsAtTheLast() {
        for (int i = 0; i < 3; i++) {
            Examples.ALL.forEach(e -> press(Landmarks.EXAMPLE + e.key()));
            frames.step();
        }
        String last = Examples.ALL.get(Examples.ALL.size() - 1).key();
        until("the last", b -> b.key().equals(last));
        frames.until("only its cards", () -> wiring.ui().canvas().places().keySet().stream().allMatch(n -> n.contains(last)));
    }

    /** Answers a question as pressing the button labelled {@link #answer} would, and remembers what was asked. */
    private final class Answering implements Dialogs {

        @Override
        public void ask(Modal modal) {
            asked.add(modal.title());
            shell.bus().publish(Answer.TOPIC, (Answer) modal.buttons().stream().filter(b -> b.label().equals(answer))
                    .findFirst().orElseThrow().message());
        }

        @Override
        public void pick(dev.vexelray.framework.core.PickFile request,
                         sibarum.atchung.Sender<dev.vexelray.framework.core.Picked> picked) {
            throw new AssertionError("nothing here picks a file");
        }
    }

    private final List<String> asked = new ArrayList<>();
    private String answer = "Cancel";

    private void press(Intent.Command c) {
        press(c.landmark());
    }

    private Board said(String message) {
        return until(message, b -> b.message().startsWith(message));
    }

    /** From nothing to the golden pair, by the buttons, and back to the start and forward again by the window's undo. */
    @Test
    void aGraphIsBuiltByTheButtonsAndUndoneByTheWindow() {
        press(Intent.Command.NEW_GRAPH);
        until("a graph of their own", b -> b.key().equals("mine-1"));
        type("1");
        said("Gave a the value 1");
        press(Intent.Command.OPEN_PLUS);
        said("Opened a by +");
        pick(3);
        type("-1");
        Board golden = said("Gave d the value -1");
        assertEquals("(1 + √5)/2", golden.value(1));
        frames.until("four cards", () -> wiring.ui().canvas().places().size() == 4);
        for (int left = 2; left >= 0; left--) {
            int past = left;
            press(Landmarks.UNDO);
            until(left + " left to undo", b -> b.undo().past() == past);
        }
        assertEquals(1, newest().graph().places().size());
        for (int i = 1; i <= 3; i++) {
            int past = i;
            press(Landmarks.REDO);
            until(i + " done again", b -> b.undo().past() == past);
        }
        assertEquals(golden.sheet(), newest().sheet());
        // Another graph has a past of its own, and this one's is not in the way of it.
        open("closing");
        frames.until("the window to have nothing to undo", () -> !shell.gui().history().canUndo());
    }

    /** Pointing at one value turns everything that hangs on it, no board is made for it, and leaving turns it back. */
    @Test
    void pointingAtAValueThatIsOneOfTwoShowsTheOther() {
        open("golden");
        String side = Landmarks.place("golden", 0);
        String more = Landmarks.place("golden", 5);
        frames.until("the values written", () -> wiring.ui().canvas().written().values().stream().allMatch(part -> part == 1));
        assertEquals("(1 + √5)/2", wiring.ui().canvas().reads().get(side));
        int before = boards.all().size();
        shell.bus().publish(Hovered.TOPIC, new Hovered("main." + more, Picked.place(5), true));
        frames.until("both the other way", () -> wiring.ui().canvas().reads().get(side).equals("(1 - √5)/2")
                && wiring.ui().canvas().reads().get(more).equals("(3 - √5)/2"));
        shell.bus().publish(Hovered.TOPIC, new Hovered("main." + more, Picked.place(5), false));
        frames.until("both back", () -> wiring.ui().canvas().reads().get(side).equals("(1 + √5)/2")
                && wiring.ui().canvas().reads().get(more).equals("(3 + √5)/2"));
        assertEquals(before, boards.all().size(), "looking changes nothing");
        // Exchanged while it is glimpsed: what was the other is now its own, and stays when the pointer goes.
        shell.bus().publish(Hovered.TOPIC, new Hovered("main." + more, Picked.place(5), true));
        frames.until("the other way", () -> wiring.ui().canvas().reads().get(side).equals("(1 - √5)/2"));
        pick(0);
        press(Intent.Command.EXCHANGE.landmark());
        until("the smaller side", b -> b.value(0).equals("(1 - √5)/2"));
        shell.bus().publish(Hovered.TOPIC, new Hovered("main." + more, Picked.place(5), false));
        frames.until("it stays", () -> wiring.ui().canvas().reads().get(side).equals("(1 - √5)/2"));
    }

    /** Folded by its button or its chord, a panel is a strip with nothing in it to press; asking for the value opens it. */
    @Test
    void aSidePanelFoldsAndOpens() {
        shell.bus().publish(Button.PRESSED, new Button.Pressed("main." + Landmarks.FOLD_LEFT));
        frames.until("the left folded", () -> wiring.ui().openness()[0] == 0);
        assertEquals(1, wiring.ui().openness()[1]);
        shell.bus().publish(Fold.TOPIC, Fold.NO_ROOM);
        frames.until("no room for both", () -> !wiring.ui().folds().room());
        shell.bus().publish(Button.PRESSED, new Button.Pressed("main." + Landmarks.FOLD_LEFT));
        frames.until("the left in the right's place", () -> wiring.ui().openness()[0] == 1 && wiring.ui().openness()[1] == 0);
        press(Intent.Command.NEW_GRAPH);
        until("a graph just begun", Board::beginning);
        press(Landmarks.FIRST_VALUE);
        frames.until("the value to type in", () -> wiring.ui().openness()[0] == 0 && wiring.ui().openness()[1] == 1);
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.FOLD_RIGHT));
        frames.until("both folded", () -> wiring.ui().openness()[0] == 0 && wiring.ui().openness()[1] == 0);
    }

    /** One step out and two in, however often it is asked for; and a step back from an end is a whole step. */
    @Test
    void zoomGoesOneStepOutAndTwoIn() {
        zoom(Intent.Command.ZOOM_IN, 5, 1.5625f);
        zoom(Intent.Command.ZOOM_OUT, 1, 1.25f);
        zoom(Intent.Command.ZOOM_OUT, 5, .8f);
        zoom(Intent.Command.ZOOM_RESET, 1, 1);
    }

    private void zoom(Intent.Command which, int times, float ends) {
        for (int i = 0; i < times; i++) {
            shell.bus().publish(Intent.INTENTS, new Intent(which));
            frames.step();
        }
        var now = dev.vexelray.gui.core.spi.Seams.of(shell.gui()).zoom();
        frames.until("zoom " + ends, () -> Math.abs(now.value() - ends) < 1e-3);
        for (int i = 0; i < 5; i++) {
            frames.step();
        }
        assertEquals(ends, now.value(), 1e-3, "and it stays there");
    }

    /** The beam writes a value once: it does not go back over one that is there, nor over one on its way out. */
    @Test
    void theBeamWritesAValueOnce() {
        open("golden");
        frames.until("the values written", () -> wiring.ui().canvas().written().keySet().stream().allMatch(n -> n.contains("golden"))
                && wiring.ui().canvas().written().values().stream().allMatch(part -> part == 1));
        open("closing");
        boolean[] writing = new boolean[1];
        frames.until("the new values written", () -> {
            var written = wiring.ui().canvas().written();
            written.forEach((name, part) -> {
                assertTrue(!name.contains("golden") || part == 1, name + " is leaving");
                writing[0] |= name.contains("closing") && part > 0 && part < 1;
            });
            return writing[0] && written.values().stream().allMatch(part -> part == 1);
        });
    }

    /** The first moves are there while there is nothing else, do what they say, and what is refused is pointed at. */
    @Test
    void aGraphJustBegunOffersItsFirstMoves() {
        press(Intent.Command.NEW_GRAPH);
        until("a graph just begun", Board::beginning);
        press(Landmarks.FIRST_VALUE);
        press(Landmarks.FIRST + "open-times");
        said("Opened a by ×");
        assertFalse(newest().beginning());
        press(Intent.Command.OPEN_TIMES);
        assertEquals(0, until("the pair pointed at", Board::alert).pointed().orElseThrow());
        for (int i = 0; i < 5; i++) {
            frames.step();
        }
        press(Intent.Command.CLEAR_LOOSE);
        said("Cleared 3 loose places");
        frames.until("the one card", () -> wiring.ui().canvas().places().size() == 1);
        until("begun again", Board::beginning);
    }

    /** What is new sets off from what it came from, and ends where it was put. */
    @Test
    void anOpenedPairGrowsOutOfItsPlace() {
        press(Intent.Command.NEW_GRAPH);
        until("a graph of their own", b -> b.key().equals("mine-1"));
        frames.until("the card at rest", () -> near("place.mine-1-0", newest().graph().place(0).x(),
                newest().graph().place(0).y()));
        At from = wiring.ui().canvas().places().get("place.mine-1-0");
        press(Intent.Command.OPEN_TIMES);
        frames.until("the pair", () -> wiring.ui().canvas().places().containsKey("place.mine-1-1"));
        At first = wiring.ui().canvas().places().get("place.mine-1-1");
        At goal = newest().graph().places().stream().filter(p -> p.id() == 1).map(p -> new At(p.x(), p.y())).findFirst().orElseThrow();
        assertTrue(Math.hypot(first.x() - from.x(), first.y() - from.y()) < Math.hypot(goal.x() - from.x(), goal.y() - from.y()) * .8,
                first + " has not just left " + from + " for " + goal);
        frames.until("it where it was put", () -> near("place.mine-1-1", goal.x(), goal.y()));
    }

    /** Joined, parted, renamed and removed, with everything on the canvas following. */
    @Test
    void aGraphIsChangedAndTheCanvasFollows() {
        open("closing");
        pick(0);
        press(Intent.Command.JOIN_WITH);
        until("waiting for the other", b -> b.joining().isPresent());
        shell.bus().publish(Tapped.TOPIC, new Tapped("main.place.closing-3", Picked.place(3)));
        said("product and a are one place now");
        frames.until("three cards", () -> wiring.ui().canvas().places().size() == 3);
        press(Intent.Command.PART);
        said("Parted a and product again");
        frames.until("four cards", () -> wiring.ui().canvas().places().size() == 4);
        shell.bus().publish(TextField.SUBMITTED, new TextField.Submitted("main." + Landmarks.CALLED, "alpha"));
        said("Called a alpha");
        press(Intent.Command.REMOVE);
        said("Removed alpha");
        frames.until("three cards again", () -> wiring.ui().canvas().places().size() == 3);
    }

    /** Losing a graph is asked about: no keeps it, yes loses it, and its file with it. */
    @Test
    void removingAGraphIsAskedAndWhatIsLeftIsThereNextTime() {
        press(Intent.Command.NEW_GRAPH);
        until("one", b -> b.key().equals("mine-1"));
        press(Intent.Command.NEW_GRAPH);
        until("two", b -> b.key().equals("mine-2"));
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.PICK_NOTHING));
        until("nothing picked", b -> b.picked().equals(Picked.NOTHING));
        press(Intent.Command.REMOVE);
        frames.until("the question", () -> asked.size() == 1);
        for (int i = 0; i < 5; i++) {
            frames.step();
        }
        assertEquals(2, newest().own().size(), "they said no");
        answer = "Remove";
        press(Intent.Command.REMOVE);
        until("one left", b -> b.own().size() == 1 && b.key().equals("foundation"));
        assertEquals(List.of("Remove this graph?", "Remove this graph?"), asked);
        open("mine-1");
        Path graphs = home.resolve("graphs");
        frames.until("the files to follow", () -> graphs.resolve("mine-1.graph.txt").toFile().exists()
                && !graphs.resolve("mine-2.graph.txt").toFile().exists());
        dispose();
        build("mine-1");
        assertEquals("My graph", newest().name());
    }
}
