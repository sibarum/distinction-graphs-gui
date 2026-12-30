package sibarum.algcad;

import dev.vexelray.framework.core.PickFile;
import dev.vexelray.framework.core.Picked;
import dev.vexelray.framework.core.WindowOpened;
import dev.vexelray.framework.shell.Dialogs;
import dev.vexelray.framework.shell.Frames;
import dev.vexelray.framework.shell.Heard;
import dev.vexelray.framework.shell.Shell;
import dev.vexelray.framework.shell.VexelApplication;
import dev.vexelray.gui.core.Cuts;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.layout.NodeLayout;
import dev.vexelray.gui.core.layout.Rect;
import dev.vexelray.gui.core.spi.Seams;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Modal;
import dev.vexelray.gui.widget.Slider;
import dev.vexelray.gui.widget.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sibarum.atchung.Sender;
import sibarum.algcad.core.Board;
import sibarum.algcad.core.Making;
import sibarum.algcad.core.Style;
import sibarum.algcad.core.Styles;
import sibarum.algcad.core.Widths;
import sibarum.tactroller.api.InputEvent;
import sibarum.tactroller.api.Key;
import sibarum.tactroller.api.MouseButton;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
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
        again();
        until("the old one offered", b -> b.blank() && "hollow ball".equals(b.previous()));
        press(Landmarks.SHEET_BRING_BACK);
        until("it back", x -> lines(x).equals(was));
    }

    /** Its old field has gone by then, and the new one answers to the same name. */
    @Test
    void aLineComesBackLongAfterItWent() {
        String was = lines(newest());
        int line = newest().lines().get(2).id();
        for (int i = 0; i < 2; i++) {
            TextField field = wiring.ui().field(line);
            press(Landmarks.REMOVE + line);
            until("it gone", b -> b.lines().size() == 7);
            frames.until("off the screen", () -> field.node().layout() == NodeLayout.ABSENT);
            ask(Intent.Command.UNDO);
            until("it back", b -> lines(b).equals(was));
            frames.until("in a field", () -> wiring.ui().field(line) != null && wiring.ui().field(line) != field);
        }
    }

    /** The caret is where the change is, and redoing goes back to its line from wherever the person went since. */
    @Test
    void undoneAndRedoneWhereTheChangeIs() {
        int line = newest().lines().get(3).id();
        int last = newest().lines().getLast().id();
        shell.bus().publish(LineMessages.Focused.TOPIC, new LineMessages.Focused(line));
        until("that line", b -> b.current() == line);
        TextField field = wiring.ui().field(line);
        String was = field.text();
        field.text("b" + was).caret(1);
        until("it typed", b -> text(b).equals("b" + was));
        shell.bus().publish(LineMessages.Focused.TOPIC, new LineMessages.Focused(last));
        until("the last line", b -> b.current() == last);
        ask(Intent.Command.UNDO);
        until("that line again", b -> b.current() == line && text(b).equals(was));
        frames.until("undone in its field", () -> field.text().equals(was));
        assertEquals(0, field.caret());
        // The window's own history is what the keys ask, and holds the way forward only by then.
        ask(Intent.Command.REDO);
        until("redone, and there", b -> b.current() == line && text(b).equals("b" + was));
        frames.until("in its field", () -> field.text().equals("b" + was));
        assertEquals(1, field.caret());
    }

    /** What could not be kept is kept at the next step, though that changes nothing. */
    @Test
    void whatCouldNotBeKeptIsTriedAgain() throws Exception {
        press("make.ball");
        frames.until("it kept", () -> kept().equals(lines(newest())) && newest().lines().size() == 9);
        Path file;
        try (var files = Files.walk(home)) {
            file = files.filter(p -> p.endsWith("drawing.txt")).findFirst().orElseThrow();
        }
        Path way = Files.createDirectory(file.resolveSibling("drawing.txt.new"));
        press("make.box");
        until("why not", b -> b.message().startsWith("Could not save"));
        Files.delete(way);
        shell.bus().publish(LineMessages.Focused.TOPIC, new LineMessages.Focused(newest().lines().getFirst().id()));
        frames.until("it kept after all", () -> kept().equals(lines(newest())));
        until("nothing to say", b -> b.message().isEmpty());
    }

    private void ask(Intent.Command c) {
        shell.bus().publish(Intent.INTENTS, new Intent(c));
    }

    /** What the system's pickers were asked for, and who to answer. None is ever shown in a test. */
    private final List<PickFile> asked = new CopyOnWriteArrayList<>();
    private volatile Sender<Picked> answer;

    private void pickers() {
        shell.dialogs(new Dialogs() {
            @Override
            public void ask(Modal modal) {
                throw new AssertionError(modal.title());
            }

            @Override
            public void pick(PickFile request, Sender<Picked> to) {
                answer = to;
                asked.add(request);
            }
        });
    }

    private PickFile picker(Intent.Command c, int which) {
        ask(c);
        frames.until("a picker", () -> asked.size() == which);
        return asked.getLast();
    }

    private void pick(Path file) {
        answer.send(new Picked(asked.getLast().id(), file == null ? "" : file.toString()));
    }

    private static String read(Path file) {
        try {
            return Files.exists(file) ? Files.readString(file) : "none";
        } catch (java.io.IOException e) {
            return "";
        }
    }

    /** Asked where once, and then written there; Save as asks again, and the drawing goes on in the new file. */
    @Test
    void aDrawingIsSavedWhereItWasSaidToBe() {
        pickers();
        Path one = home.resolve("one.txt");
        Path two = home.resolve("two.txt");
        String first = lines(newest());
        PickFile p = picker(Intent.Command.SAVE, 1);
        assertEquals(PickFile.Kind.SAVE, p.kind());
        assertEquals("hollow ball.txt", p.name());
        press("make.ball");   // while the picker is up: not in what was asked to be saved
        until("a ball", b -> b.lines().size() == 9);
        pick(one);
        until("saved", b -> b.message().equals("Saved one.txt"));
        assertEquals(first + "\n", read(one));
        String second = lines(newest());
        ask(Intent.Command.SAVE);
        frames.until("saved with no asking", () -> read(one).equals(second + "\n"));
        assertEquals(1, asked.size());
        ask(Intent.Command.UNDO);   // to before it had a file, and it is the same drawing still
        until("undone", b -> lines(b).equals(first));
        ask(Intent.Command.SAVE);
        frames.until("saved there all the same", () -> read(one).equals(first + "\n"));
        assertEquals("one.txt", picker(Intent.Command.SAVE_AS, 2).name());
        pick(two);
        until("saved as", b -> b.message().equals("Saved two.txt"));
        press("make.box");
        until("a box", b -> b.lines().size() == 9);
        ask(Intent.Command.SAVE);
        frames.until("saved in the second", () -> read(two).equals(lines(newest()) + "\n"));
        assertEquals(first + "\n", read(one), "and the first as it was left");
    }

    /** Opened, it is one undo from the drawing before it, and each is saved in its own file. */
    @Test
    void aDrawingIsOpenedAndUndone() throws Exception {
        pickers();
        String was = lines(newest());
        Path mine = home.resolve("mine.txt");
        picker(Intent.Command.SAVE, 1);
        pick(mine);
        until("saved", b -> b.message().equals("Saved mine.txt"));
        Path other = Files.writeString(home.resolve("other.txt"), "# other\nb: x² + y² + z² ≤ 1\n");
        assertEquals(PickFile.Kind.OPEN, picker(Intent.Command.OPEN, 2).kind());
        pick(other);
        until("opened", b -> lines(b).equals("# other\nb: x² + y² + z² ≤ 1") && b.reading().drawn().equals(List.of("b")));
        assertEquals("other", newest().name());
        ask(Intent.Command.UNDO);
        until("the one before", b -> lines(b).equals(was));
        press("make.ball");
        until("a ball", b -> b.lines().size() == 9);
        ask(Intent.Command.SAVE);
        frames.until("saved in its own file", () -> read(mine).equals(lines(newest()) + "\n"));
        assertEquals("# other\nb: x² + y² + z² ≤ 1\n", read(other), "and not over the other");
        ask(Intent.Command.NEW);
        until("nothing", Board::blank);
        picker(Intent.Command.SAVE, 3);
        assertEquals("untitled.txt", asked.getLast().name(), "a new one has no file");
        pick(null);
        picker(Intent.Command.OPEN, 4);
        pick(home.resolve("none.txt"));
        until("why not", b -> b.message().startsWith("Could not open"));
        assertTrue(newest().blank(), "and nothing is opened");
    }

    /** One picker at a time, and the answer to somebody else's is not ours. */
    @Test
    void aSecondPickerIsNotAskedFor() {
        pickers();
        String was = lines(newest());
        picker(Intent.Command.OPEN, 1);
        ask(Intent.Command.OPEN);
        ask(Intent.Command.SAVE);
        shell.bus().publish(Picked.TOPIC, new Picked(7, home.toString()));
        press("make.ball");
        until("a ball", b -> b.lines().size() == 9);
        assertEquals(1, asked.size());
        pick(null);
        ask(Intent.Command.UNDO);
        until("as it was", b -> lines(b).equals(was));
        picker(Intent.Command.OPEN, 2);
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

    /** Each divider is dragged: its panel changes, the other does not, and the picture always keeps a share. */
    @Test
    void thePanelsAreDraggedWiderAndNarrower() {
        frames.until("the picture", () -> pictureAt().w() > 100);
        Rect was = pictureAt();
        drag(Math.round(was.x()) - 2, -80);
        frames.until("the lines narrower", () -> Math.abs(pictureAt().x() - (was.x() - 80)) < 2);
        assertEquals(was.x() + was.w(), pictureAt().x() + pictureAt().w(), 1, "the right panel stays");
        drag(Math.round(was.x() + was.w()) + 2, -60);
        frames.until("the right panel wider", () -> Math.abs(pictureAt().w() - (was.w() + 20)) < 2);
        drag(Math.round(pictureAt().x()) - 2, 5000);
        for (int i = 0; i < 20; i++) {
            frames.step();
        }
        assertTrue(pictureAt().w() > 200, "the picture keeps a share, and has " + pictureAt().w());
        assertEquals(was.x() + was.w() - 60, pictureAt().x() + pictureAt().w(), 2, "and the right panel its width");
    }

    /** The next run opens with the panels as wide as they were left. */
    @Test
    void thePanelsAreAsWideNextTime() throws Exception {
        frames.until("the picture", () -> pictureAt().w() > 100);
        Rect was = pictureAt();
        drag(Math.round(was.x()) - 2, -80);
        drag(Math.round(was.x() + was.w()) + 2, -60);
        frames.until("both dragged", () -> Math.abs(pictureAt().x() - (was.x() - 80)) < 1 && Math.abs(pictureAt().w() - (was.w() + 20)) < 1);
        // Asked of the settings, and not of their file: one being read cannot be written over in Windows. That the job writes it
        // is WidthsTest's; saving here waits for a job that is at it.
        frames.until("both kept", () -> Widths.of(shell.settings(), Landmarks.PANEL_LEFT) > 0
                && Widths.of(shell.settings(), Landmarks.PANEL_RIGHT) > 0);
        shell.settings().save();
        again();
        frames.until("the picture again", () -> pictureAt().w() > 100);
        assertEquals(was.x() - 80, pictureAt().x(), 1);
        assertEquals(was.w() + 20, pictureAt().w(), 1);
    }

    /** Another run of the application, in the same home. */
    private void again() throws Exception {
        assertEquals(List.of(), cuts.found());
        cuts.close();
        shell.disposer().close();
        shell = VexelApplication.tree(wiring = new AlgCadAppWiring(), new String[0]);
        frames = VexelApplication.frames(shell);
        boards = frames.hear(Board.TOPIC);
        cuts = Cuts.watch(shell.gui());
        shell.bus().publish(WindowOpened.TOPIC, new WindowOpened("main"));
    }

    private Rect pictureAt() {
        return wiring.ui().picture().layout().rect();
    }

    private void drag(int x, int by) {
        int y = Math.round(pictureAt().y() + pictureAt().h() / 2);
        shell.bus().publish(shell.gui().input(), new InputEvent.PointerMoved(x, y, 0, 0, System.nanoTime()));
        frames.step();
        shell.bus().publish(shell.gui().input(), new InputEvent.ButtonPressed(MouseButton.LEFT, x, y, System.nanoTime()));
        frames.step();
        for (int i = 1; i <= 4; i++) {
            shell.bus().publish(shell.gui().input(), new InputEvent.PointerMoved(x + by * i / 4, y, by / 4, 0, System.nanoTime()));
            frames.step();
        }
        shell.bus().publish(shell.gui().input(), new InputEvent.ButtonReleased(MouseButton.LEFT, x + by, y, System.nanoTime()));
        frames.step();
    }

    private void press(Node at) {
        Rect r = at.layout().visibleRect();
        int x = Math.round(r.x() + r.w() / 2);
        int y = Math.round(r.y() + r.h() / 2);
        shell.bus().publish(shell.gui().input(), new InputEvent.ButtonPressed(MouseButton.LEFT, x, y, System.nanoTime()));
        shell.bus().publish(shell.gui().input(), new InputEvent.ButtonReleased(MouseButton.LEFT, x, y, System.nanoTime()));
    }

    /** Each tile shows the drawing in its style, from a shader of its own, and changes nothing in it. The last is there next time. */
    @Test
    void theDrawingIsShownInEachStyle() throws Exception {
        frames.until("the first picture", () -> wiring.view().scene.view() != null);
        frames.until("the tabs", () -> wiring.ui().pages().header(1).layout().present());
        press(wiring.ui().pages().header(1));
        frames.until("the tiles", () -> wiring.ui().tiles().tile(Style.SOLID).layout().visibleRect().h() > 30);
        settled();
        Board was = newest();
        List<Style> all = new ArrayList<>(List.of(Style.values()));
        all.remove(Style.GLOW);
        all.add(Style.GLOW);
        all.add(Style.DEPTH);
        for (Style style : all) {
            var before = wiring.view().scene.view();
            press(wiring.ui().tiles().tile(style));
            frames.until(style.label, () -> wiring.view().scene.view() != before);
            assertEquals(style, wiring.ui().tiles().chosen());
            assertEquals(was.reading().program().orElseThrow().values(), wiring.view().scene.values(), "the numbers are as they were");
        }
        assertEquals(was.undo(), newest().undo(), "it is not a change to the drawing");
        var before = wiring.view().scene.view();
        press(wiring.ui().tiles().tile(Style.DEPTH));
        settled();
        assertSame(before, wiring.view().scene.view(), "the one shown already is not made again");
        frames.until("it kept", () -> Styles.of(shell.settings()) == Style.DEPTH);
        shell.settings().save();
        again();
        assertEquals(Style.DEPTH, wiring.ui().tiles().chosen());
    }

    /** A number turned in another style makes no shader, as in the first. */
    @Test
    void aNumberTurnedInAnotherStyleIsTheSameShader() {
        shell.bus().publish(StyleMessages.Chosen.TOPIC, new StyleMessages.Chosen(Style.SOLID));
        frames.until("solid", () -> wiring.view().scene.view() != null && wiring.view().drawnAs() == Style.SOLID);
        var solid = wiring.view().scene.view();
        int line = newest().lines().get(4).id();
        shell.bus().publish(LineMessages.Focused.TOPIC, new LineMessages.Focused(line));
        until("that line", b -> b.current() == line && b.numbers().size() == 2);
        List<Double> was = wiring.view().scene.values();
        shell.bus().publish(Slider.CHANGED, new Slider.Changed("main." + Landmarks.NUMBER + line + ".0", .2f));
        frames.until("the number", () -> !wiring.view().scene.values().equals(was));
        settled();
        assertSame(solid, wiring.view().scene.view());
    }

    private static List<Integer> ids(Board b) {
        return b.lines().stream().map(l -> l.id()).toList();
    }

    private static List<Integer> with(List<Integer> ids, int line, int to) {
        List<Integer> all = new ArrayList<>(ids);
        all.remove((Integer) line);
        all.add(to, line);
        return all;
    }

    /** With Alt held. */
    private void key(Key key) {
        shell.bus().publish(shell.gui().input(), new InputEvent.KeyPressed(Key.LEFT_ALT, System.nanoTime()));
        shell.bus().publish(shell.gui().input(), new InputEvent.KeyPressed(key, System.nanoTime()));
        shell.bus().publish(shell.gui().input(), new InputEvent.KeyReleased(key, System.nanoTime()));
        shell.bus().publish(shell.gui().input(), new InputEvent.KeyReleased(Key.LEFT_ALT, System.nanoTime()));
    }

    private float top(int line) {
        return wiring.ui().field(line).node().layout().rect().y();
    }

    private void open() {
        List<Integer> ids = ids(newest());
        frames.until("the lines to be open", () -> ids.stream().allMatch(id -> wiring.ui().field(id) != null
                && wiring.ui().field(id).node().layout().visibleRect().h() > 30));
    }

    /** The keys move the line itself: the same field, still typed in, and each press is undone by itself. */
    @Test
    void aLineIsMovedByItsKeys() {
        open();
        List<Integer> was = ids(newest());
        int line = was.get(4);
        TextField field = wiring.ui().field(line);
        click(line);
        until("that line", b -> b.current() == line && b.reading().notes().containsKey(line));
        int past = newest().undo().past();
        key(Key.UP);
        until("it up", b -> ids(b).equals(with(was, line, 3)));
        key(Key.UP);
        Board b = until("it up again", x -> ids(x).equals(with(was, line, 2)));
        assertEquals(past + 2, b.undo().past());
        assertEquals(line, b.current());
        frames.until("it shown there", () -> top(line) < top(was.get(2)));
        assertSame(field, wiring.ui().field(line), "the same field, moved");
        assertTrue(keyboard(line), "and typed in still");
        assertTrue(newest().reading().notes().containsKey(line), "with what is said beneath it");
        frames.until("it kept", () -> kept().equals(lines(newest())));
        ask(Intent.Command.UNDO);
        until("one back", x -> ids(x).equals(with(was, line, 3)));
        ask(Intent.Command.UNDO);
        until("as it was", x -> ids(x).equals(was) && x.reading().drawn().equals(List.of("s")));
        ask(Intent.Command.REDO);
        until("redone, and on it", x -> ids(x).equals(with(was, line, 3)) && x.current() == line);
        assertTrue(keyboard(line));
    }

    /** Until nothing slides, which takes time and not frames: these come faster than a window's. */
    private void settled() {
        long until = System.nanoTime() + 400_000_000L;
        while (System.nanoTime() < until) {
            frames.step();
        }
    }

    private void pointer(int line, int... down) {
        Rect at = wiring.ui().number(line).layout().visibleRect();
        int x = Math.round(at.x() + at.w() / 2);
        int y = Math.round(at.y() + at.h() / 2);
        shell.bus().publish(shell.gui().input(), new InputEvent.ButtonPressed(MouseButton.LEFT, x, y, System.nanoTime()));
        frames.step();
        int was = 0;
        for (int to : down) {
            for (int i = 1; i <= 10; i++) {
                int now = was + (to - was) * i / 10;
                int before = was + (to - was) * (i - 1) / 10;
                shell.bus().publish(shell.gui().input(), new InputEvent.PointerMoved(x, y + now, 0, now - before, System.nanoTime()));
                frames.step();
            }
            was = to;
        }
        shell.bus().publish(shell.gui().input(), new InputEvent.ButtonReleased(MouseButton.LEFT, x, y + was, System.nanoTime()));
        frames.step();
    }

    /** By its number, past several and part of the way back: one change, however many lines it passed. */
    @Test
    void aLineIsDraggedByItsNumber() {
        open();
        List<Integer> was = ids(newest());
        int line = was.get(1);
        TextField field = wiring.ui().field(line);
        int past = newest().undo().past();
        pointer(line, 5000, -5000);
        until("it first, and the person on it", b -> ids(b).equals(with(was, line, 0)) && b.current() == line);
        assertEquals(past + 1, newest().undo().past(), "one to undo");
        assertTrue(keyboard(line), "and the keyboard is in it");
        assertSame(field, wiring.ui().field(line));
        frames.until("it shown there", () -> top(line) < top(was.get(0)));
        settled();
        pointer(line, 5000);
        until("it last", b -> ids(b).equals(with(was, line, was.size() - 1)));
        assertEquals(past + 2, newest().undo().past(), "the next drag is another");
        ask(Intent.Command.UNDO);
        until("back to first", b -> ids(b).equals(with(was, line, 0)));
        ask(Intent.Command.UNDO);
        until("as it was", b -> ids(b).equals(was));
    }

    /** The sliders above it stay open meanwhile, so that the line is where the pointer is and not somewhere above. */
    @Test
    void aDraggedLineStaysUnderThePointer() {
        open();
        List<Integer> was = ids(newest());
        click(was.get(3));
        until("a line with sliders", b -> b.current() == was.get(3) && !b.numbers().isEmpty());
        settled();
        int line = was.get(6);
        pointer(line, Math.round(top(was.get(1)) - top(line)));
        until("it second", b -> ids(b).equals(with(was, line, 1)) && b.current() == line);
    }

    /** Pressed and hardly moved, a number is a way to its line, though the sliders of the one before close above it. */
    @Test
    void aPressOnANumberMovesNothing() {
        open();
        List<Integer> was = ids(newest());
        click(was.get(3));
        until("a line with sliders", b -> b.current() == was.get(3) && !b.numbers().isEmpty());
        settled();
        int past = newest().undo().past();
        int line = was.get(5);
        pointer(line, 3, -3, 2);
        until("on it", b -> b.current() == line);
        settled();
        assertEquals(was, ids(newest()));
        assertEquals(past, newest().undo().past());
        assertTrue(keyboard(line));
        pointer(line, 1);   // on the line the person is on already
        settled();
        assertTrue(keyboard(line), "a press does not take the keyboard away");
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
