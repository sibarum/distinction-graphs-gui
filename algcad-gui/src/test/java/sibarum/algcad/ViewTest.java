package sibarum.algcad;

import dev.vexelray.framework.core.WindowOpened;
import dev.vexelray.framework.shell.Frames;
import dev.vexelray.framework.shell.Heard;
import dev.vexelray.framework.shell.Shell;
import dev.vexelray.framework.shell.VexelApplication;
import dev.vexelray.gui.core.Cuts;
import dev.vexelray.gui.core.layout.Rect;
import dev.vexelray.gui.core.spi.Seams;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Slider;
import dev.vexelray.gui.widget.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sibarum.algcad.core.Board;
import sibarum.algcad.core.Making;
import sibarum.tactroller.api.InputEvent;
import sibarum.tactroller.api.MouseButton;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The whole application, built headless by the generated wiring and driven by the messages a person's gestures send. */
class ViewTest {

    @TempDir
    Path home;

    private Shell shell;
    private AlgCadAppWiring wiring;
    private Frames frames;
    private Heard<Board> boards;
    /** What changed on screen in one frame, which every test here then fails on. Do not take this watch out. */
    private Cuts cuts;

    @BeforeEach
    void build() {
        // A home of the test's own: the person's own drawing is never read or written.
        System.setProperty("algcad.home", home.toString());
        wiring = new AlgCadAppWiring();
        shell = VexelApplication.tree(wiring, new String[0]);
        frames = VexelApplication.frames(shell);
        boards = frames.hear(Board.TOPIC);
        cuts = Cuts.watch(shell.gui());
        shell.bus().publish(WindowOpened.TOPIC, new WindowOpened("main"));
        until("the first drawing, read", b -> b.reading().drawn().equals(List.of("s")));
    }

    @AfterEach
    void dispose() {
        List<Cuts.Cut> found = cuts.found();
        cuts.close();
        shell.disposer().close();
        assertEquals(List.of(), found, "changed on screen in one frame; keep the node and change it (see cuts)");
    }

    private Board until(String what, Predicate<Board> holds) {
        frames.until(what, () -> !boards.all().isEmpty() && holds.test(newest()));
        return newest();
    }

    private Board newest() {
        return boards.all().getLast();
    }

    private void press(String landmark) {
        shell.bus().publish(Button.PRESSED, new Button.Pressed("main." + landmark));
    }

    private static String text(Board b) {
        return b.lines().stream().filter(l -> l.id() == b.current()).findFirst().orElseThrow().text();
    }

    @Test
    void everyFlowStartsOnAWidget() {
        assertEquals(List.of(), frames.unanswered());
    }

    @Test
    void everyButtonWritesALineThatIsDrawn() {
        for (Making m : List.of(Making.BALL, Making.BOX, Making.BLEND, Making.TURN, Making.CONE, Making.CUT)) {
            int before = newest().lines().size();
            press(Landmarks.MAKE + m.name().toLowerCase(Locale.ROOT));
            Board b = until(m.label, x -> x.lines().size() == before + 1
                    && x.reading().drawn().contains(text(x).split("[ :]")[0]));
            assertTrue(b.reading().notes().values().stream().noneMatch(n -> n.alert()), b.reading().notes().toString());
        }
    }

    /** Typing in the field itself: a code becomes its sign, the drawing follows, and it is undone and kept. */
    @Test
    void whatIsTypedIsReadUndoneAndKept() throws Exception {
        press("make.ball");
        int line = until("a ball", b -> text(b).startsWith("c:")).current();
        frames.until("its field", () -> wiring.ui().field(line) != null);
        TextField field = wiring.ui().field(line);
        field.text("c: x² + y² + z² <=").caret(18);
        until("the sign", b -> text(b).equals("c: x² + y² + z² ≤"));
        assertEquals("c: x² + y² + z² ≤", field.text());
        until("why it cannot be read", b -> b.reading().notes().containsKey(line) && b.reading().notes().get(line).alert());
        assertTrue(newest().reading().program().isPresent(), "the rest is still drawn");
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.UNDO));
        until("the ball back", b -> text(b).equals("c: x² + y² + z² ≤ 1"));
        frames.until("in its field", () -> field.text().equals("c: x² + y² + z² ≤ 1"));
        frames.until("it to be kept", () -> kept().endsWith("c: x² + y² + z² ≤ 1"));
    }

    private String kept() {
        return kept("drawing.txt");
    }

    private String kept(String name) {
        try (var files = Files.walk(home)) {
            Path file = files.filter(p -> p.endsWith(name)).findFirst().orElse(null);
            return file == null ? "none" : Files.readString(file);
        } catch (java.io.IOException e) {
            return "";
        }
    }

    /** A drag is many changes to the number and one to undo. */
    @Test
    void aNumberIsDraggedAndUndoneAsOne() {
        int line = newest().lines().get(4).id();
        shell.bus().publish(LineMessages.Focused.TOPIC, new LineMessages.Focused(line));
        until("that line", b -> b.current() == line && b.numbers().size() == 2);
        int past = newest().undo().past();
        String slider = "main." + Landmarks.NUMBER + line + ".0";
        for (float at : new float[] {.4f, .3f, .2f}) {
            shell.bus().publish(Slider.CHANGED, new Slider.Changed(slider, at));
            frames.step();
        }
        shell.bus().publish(Slider.COMMITTED, new Slider.Committed(slider, .2f));
        until("the number", b -> !text(b).equals("r + 3/5 = 1"));
        Board b = until("the ledger's answer", x -> x.reading().notes().containsKey(line)
                && !x.reading().notes().get(line).text().startsWith("r = 2/5"));
        assertEquals(past + 1, b.undo().past());
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.UNDO));
        until("as it was", x -> text(x).equals("r + 3/5 = 1"));
    }

    /** The number is there before the volume is, which keeps what it was meanwhile and then follows. */
    @Test
    void aNumberDoesNotWaitForTheVolume() {
        int line = newest().lines().get(4).id();
        int asks = newest().lines().getLast().id();
        Board was = until("the volume", b -> b.reading().notes().containsKey(asks));
        double before = volume(was, asks);
        shell.bus().publish(LineMessages.Focused.TOPIC, new LineMessages.Focused(line));
        until("that line", b -> b.current() == line && b.numbers().size() == 2);
        shell.bus().publish(Slider.CHANGED, new Slider.Changed("main." + Landmarks.NUMBER + line + ".0", .2f));
        until("the volume again", b -> b.reading().notes().containsKey(asks) && volume(b, asks) != before);
        List<Board> turned = boards.all().stream().filter(b -> b.reading().program().isPresent()
                && !b.reading().program().get().values().equals(was.reading().program().orElseThrow().values())).toList();
        assertEquals(before, volume(turned.getFirst(), asks), "the number came first");
        assertEquals(was.reading().program().orElseThrow().shape(), turned.getFirst().reading().program().orElseThrow().shape());
        assertTrue(boards.all().stream().dropWhile(b -> b != was).allMatch(b -> b.reading().notes().containsKey(asks)),
                "and the volume never went away");
    }

    private static double volume(Board b, int line) {
        return Double.parseDouble(b.reading().notes().get(line).text().substring(2));
    }

    private void write(String... lines) {
        press(Landmarks.SHEET_NEW);
        until("nothing", Board::blank);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                int before = i;
                press(Landmarks.SHEET_ADD);
                until("a line", b -> b.lines().size() == before + 1);
            }
            int line = newest().current();
            frames.until("its field", () -> wiring.ui().field(line) != null);
            wiring.ui().field(line).text(lines[i]);
            String text = lines[i];
            until(text, b -> text(b).equals(text));
        }
    }

    /** A page with a particle can be played, stopped, gone back in and turned while it plays; one without has nothing to play. */
    @Test
    void aParticleIsPlayed() {
        assertTrue(!playable(), "nothing moves, so there is nothing to play");
        write("f = (√(x² + y²) - 1)² + z²", "a: f ≤ 1/16", "q.x = (7/5, 0, 1/6), q.x' = (0, 3/5, 1/8), at t = 0", "q.x'' = -∇f(q.x) + …");
        Board b = until("where it goes", x -> x.track().seconds() == 60);
        assertTrue(b.reading().notes().values().stream().noneMatch(n -> n.alert()), b.reading().notes().toString());
        frames.until("the player", () -> playable());
        assertEquals("0 s of 60 s", said());
        frames.until("it drawn with the ring", () -> wiring.view().drawnWithPoint());
        shell.bus().publish(Slider.CHANGED, new Slider.Changed("main." + Landmarks.TIME, .5f));
        shell.bus().publish(Slider.COMMITTED, new Slider.Committed("main." + Landmarks.TIME, .5f));
        frames.until("half way", () -> said().equals("30 s of 60 s"));
        assertTrue(!wiring.view().scene.play().on(), "and it does not play until it is asked");
        press("do.play");
        frames.until("it to go on", () -> said().equals("31 s of 60 s"));
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.PLAY));
        frames.until("it to stop", () -> !wiring.view().scene.play().on());
        press("do.start");
        frames.until("the start", () -> said().equals("0 s of 60 s"));
        press(Landmarks.SHEET_NEW);
        until("nothing", x -> x.blank() && x.track().none());
        frames.until("no player", () -> !playable());
    }

    /** Another path is played on from the same moment. */
    @Test
    void aNumberIsTurnedWhileItPlays() {
        write("q.x = (0, 0, 1), q.x' = (1, 0, 0), at t = 0", "q.x'' = (0, 0, -1/10) + …");
        Board was = until("where it goes", x -> !x.track().none());
        frames.until("the player", () -> playable());
        press("do.play");
        frames.until("it to play", () -> said().equals("1 s of 60 s"));
        shell.bus().publish(LineMessages.Focused.TOPIC, new LineMessages.Focused(newest().lines().getFirst().id()));
        until("the first line", x -> x.current() == x.lines().getFirst().id() && x.numbers().size() == 6);
        shell.bus().publish(Slider.CHANGED, new Slider.Changed("main." + Landmarks.NUMBER + newest().current() + ".3", .9f));
        until("another path", x -> !x.track().equals(was.track()));
        frames.until("it shown", () -> wiring.view().scene.track().equals(newest().track()));
        assertTrue(wiring.view().scene.play().on(), "still playing");
        assertTrue(wiring.view().scene.play().now(System.nanoTime()) >= 1, "from where it was");
    }

    private boolean playable() {
        return wiring.ui().playable();
    }

    private String said() {
        return wiring.ui().timeSaid();
    }

    /** New puts the drawing away, where a restart finds it, and either way back gives the same lines. */
    @Test
    void newIsUndoneAndBroughtBack() throws Exception {
        String was = lines(newest());
        press(Landmarks.SHEET_NEW);
        Board b = until("nothing", x -> x.blank() && x.reading().program().isEmpty());
        assertEquals(1, b.lines().size());
        assertEquals("hollow ball", b.previous());
        frames.until("the old one kept", () -> kept("previous.txt").equals(was) && kept().isEmpty());
        press(Landmarks.SHEET_NEW);   // nothing is put away in its place
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.UNDO));
        assertEquals(null, until("it back, undone", x -> lines(x).equals(was)).previous());
        press(Landmarks.SHEET_NEW);
        until("nothing again", Board::blank);
        press(Landmarks.SHEET_BRING_BACK);
        until("it back", x -> lines(x).equals(was) && x.reading().drawn().equals(List.of("s")));
        frames.until("and kept", () -> kept().equals(was));
    }

    /** The next run opens on the empty drawing, and still has the one before. */
    @Test
    void whatWasPutAwayIsThereNextTime() throws Exception {
        String was = lines(newest());
        press(Landmarks.SHEET_NEW);
        frames.until("both kept", () -> kept("previous.txt").equals(was) && kept().isEmpty());
        assertEquals(List.of(), cuts.found());
        cuts.close();
        shell.disposer().close();
        shell = VexelApplication.tree(wiring = new AlgCadAppWiring(), new String[0]);
        frames = VexelApplication.frames(shell);
        boards = frames.hear(Board.TOPIC);
        cuts = Cuts.watch(shell.gui());
        shell.bus().publish(WindowOpened.TOPIC, new WindowOpened("main"));
        until("the old one offered", b -> b.blank() && "hollow ball".equals(b.previous()));
        press(Landmarks.SHEET_BRING_BACK);
        until("it back", x -> lines(x).equals(was));
    }

    private static String lines(Board b) {
        return String.join("\n", b.lines().stream().map(l -> l.text()).toList());
    }

    /** Clicked quickly, one line and then another, the person is on those two and no other: no answer to the first brings them back. */
    @Test
    void twoQuickClicksEndOnTheSecond() {
        List<Integer> ids = newest().lines().stream().map(l -> l.id()).toList();
        // The lines open as the window does, and one that has not has no place to be clicked.
        frames.until("the lines to be open", () -> ids.stream().allMatch(id -> wiring.ui().field(id).node().layout().visibleRect().h() > 30));
        for (int between = 1; between <= 4; between++) {
            for (int first = 1; first < 5; first++) {
                int from = boards.all().size();
                List<Integer> clicked = List.of(ids.get(first), ids.get(first + 2));
                for (int line : clicked) {
                    click(line);
                    for (int i = 0; i < between; i++) {
                        frames.step();
                        assertTrue(keyboard(line), "taken back to another line, with " + between + " frames between");
                    }
                }
                for (int i = 0; i < 30 || newest().current() != clicked.getLast(); i++) {
                    frames.step();
                    assertTrue(keyboard(clicked.getLast()), "taken back to another line, with " + between + " frames between");
                    assertTrue(i < 2000, "the drafter never heard of it");
                }
                List<Integer> went = new ArrayList<>();
                for (Board b : boards.all().subList(from, boards.all().size())) {
                    if (went.isEmpty() || went.getLast() != b.current()) {
                        went.add(b.current());
                    }
                }
                assertEquals(clicked, went.subList(Math.max(0, went.size() - 2), went.size()), "with " + between + " frames between: " + went);
                assertTrue(went.size() <= 3, "with " + between + " frames between: " + went);
                assertTrue(keyboard(clicked.getLast()), "and types there");
            }
        }
    }

    private boolean keyboard(int line) {
        return Seams.of(shell.gui()).focusState().nodeId() == wiring.ui().field(line).node().id();
    }

    private void click(int line) {
        Rect at = wiring.ui().field(line).node().layout().visibleRect();
        int x = Math.round(at.x() + at.w() / 2);
        int y = Math.round(at.y() + at.h() / 2);
        shell.bus().publish(shell.gui().input(), new InputEvent.ButtonPressed(MouseButton.LEFT, x, y, System.nanoTime()));
        shell.bus().publish(shell.gui().input(), new InputEvent.ButtonReleased(MouseButton.LEFT, x, y, System.nanoTime()));
    }

    @Test
    void aLineIsAddedAtTheEndAndAnyLineRemoved() {
        int first = newest().lines().getFirst().id();
        int second = newest().lines().get(1).id();
        click(first);
        until("the first line", b -> b.current() == first);
        press(Landmarks.SHEET_ADD);
        Board b = until("a line", x -> x.lines().size() == 9);
        assertEquals("", b.lines().getLast().text());
        assertEquals(b.lines().getLast().id(), b.current());
        press(Landmarks.REMOVE + second);
        Board c = until("another gone", x -> x.lines().size() == 8);
        assertTrue(c.lines().stream().noneMatch(l -> l.id() == second));
        assertEquals(b.current(), c.current(), "the person stays where they were");
        press(Landmarks.REMOVE + c.current());
        until("the new one gone", x -> x.lines().size() == 7 && x.current() == x.lines().getLast().id());
    }

    @Test
    void enterAndRemoveKeepTheOtherLines() {
        int first = newest().lines().getFirst().id();
        shell.bus().publish(TextField.SUBMITTED, new TextField.Submitted("main." + Landmarks.LINE + first, ""));
        Board b = until("a line", x -> x.lines().size() == 9);
        assertEquals("", b.lines().get(1).text());
        shell.bus().publish(Intent.INTENTS, new Intent(Intent.Command.REMOVE));
        until("it gone", x -> x.lines().size() == 8 && x.current() == first);
    }
}
