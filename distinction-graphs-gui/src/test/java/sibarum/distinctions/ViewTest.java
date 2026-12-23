package sibarum.distinctions;

import dev.vexelray.framework.core.WindowOpened;
import dev.vexelray.framework.shell.Frames;
import dev.vexelray.framework.shell.Heard;
import dev.vexelray.framework.shell.Shell;
import dev.vexelray.framework.shell.VexelApplication;
import dev.vexelray.gui.core.Cuts;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sibarum.distinctions.CanvasMessages.Dragged;
import sibarum.distinctions.CanvasMessages.Dropped;
import sibarum.distinctions.CanvasMessages.Tapped;
import sibarum.distinctions.core.Board;
import sibarum.distinctions.core.Board.Standing;
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.Examples;
import sibarum.distinctions.core.Picked;

import sibarum.kronometer.Dur;

import java.util.List;
import java.util.function.BooleanSupplier;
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

    private Shell shell;
    /** How far the clock has been taken, in ms. {@code KronoGui.tick} takes the moment to go to, not a step. */
    private long clock;
    private DistinctionGraphsAppWiring wiring;
    private Frames frames;
    /** Every board the explorer sent that a frame saw. */
    private Heard<Board> boards;
    /** What changed on screen in one frame, which every test here then fails on. Do not take this watch out. */
    private Cuts cuts;

    @BeforeEach
    void build() {
        wiring = new DistinctionGraphsAppWiring();
        shell = VexelApplication.tree(wiring, new String[0]);
        frames = VexelApplication.frames(shell);
        boards = frames.hear(Board.TOPIC);
        cuts = Cuts.watch(shell.gui());
        shell.bus().publish(WindowOpened.TOPIC, new WindowOpened("main"));
        until("the first example", b -> b.example().equals("foundation"));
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
        frames.until(what, rolling(() -> !boards.all().isEmpty() && holds.test(newest())));
        return newest();
    }

    /** {@code holds}, asked with the clock a frame further on: a headless frame does not tick it (FN-2), and motions play on it. */
    private BooleanSupplier rolling(BooleanSupplier holds) {
        return () -> {
            clock += 16;
            shell.krono().tick(Dur.ms(clock));
            return holds.getAsBoolean();
        };
    }

    private Board newest() {
        return boards.all().get(boards.all().size() - 1);
    }

    private void press(String landmark) {
        shell.bus().publish(Button.PRESSED, new Button.Pressed("main." + landmark));
    }

    private void open(String example) {
        press(Landmarks.EXAMPLE + example);
        until(example, b -> b.example().equals(example));
    }

    private Board pick(int place) {
        Picked what = Picked.place(place);
        shell.bus().publish(Tapped.TOPIC, new Tapped("main." + Landmarks.of(newest().example(), what), what));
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
            frames.until("only this example's cards", rolling(() -> wiring.ui().canvas().places().size() == e.graph().places().size()
                    && wiring.ui().canvas().places().keySet().stream().allMatch(n -> n.contains(e.key()))));
        }
    }

    /** Give, let go, give the other: the distinction is read the other way round, and the field says what was given. */
    @Test
    void aValueIsGivenAndLetGoFromTheField() {
        open("closing");
        pick(1);
        frames.until("the field to say what was given", rolling(() -> wiring.ui().value().text().equals("4")));
        press(Landmarks.LET_GO);
        until("b to be open", b -> b.standing(1) == Standing.OPEN);
        frames.until("the field to be empty", rolling(() -> wiring.ui().value().text().isEmpty()));
        pick(2);
        type("10");
        Board b = until("b to be computed", x -> x.standing(1) == Standing.COMPUTED);
        assertEquals("7", b.value(1));
    }

    @Test
    void whatIsNotAValueIsRefusedAndLeftInTheField() {
        open("closing");
        pick(0);
        frames.until("the field to follow", rolling(() -> wiring.ui().value().text().equals("3")));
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
        press(Landmarks.EXCHANGE);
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
        frames.until("the card at rest", rolling(() -> near(card, .2f, .28f)));
        int before = boards.all().size();
        shell.bus().publish(Dragged.TOPIC, new Dragged("main." + card, 0, new At(.4f, .5f)));
        frames.until("the card to follow", rolling(() -> near(card, .4f, .5f)));
        assertEquals(before, boards.all().size(), "a move is the view's own");
        shell.bus().publish(Dropped.TOPIC, new Dropped("main." + card, 0, new At(.45f, .5f)));
        until("the drop", b -> b.graph().place(0).x() == .45f);
        frames.until("the card where it was dropped", rolling(() -> near(card, .45f, .5f)));
        // And the run ended with the drop: the next drag is a new one.
        shell.bus().publish(Dragged.TOPIC, new Dragged("main." + card, 0, new At(.3f, .3f)));
        frames.until("the card to follow again", rolling(() -> near(card, .3f, .3f)));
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
        until("the last", b -> b.example().equals(last));
        frames.until("only its cards", rolling(() -> wiring.ui().canvas().places().keySet().stream().allMatch(n -> n.contains(last))));
    }
}
