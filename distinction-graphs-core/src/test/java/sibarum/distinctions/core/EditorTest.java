package sibarum.distinctions.core;

import sibarum.distinctions.core.EditorMessages.AddTab;
import sibarum.distinctions.core.EditorMessages.Caption;
import sibarum.distinctions.core.EditorMessages.Close;
import sibarum.distinctions.core.EditorMessages.CloseTabs;
import sibarum.distinctions.core.EditorMessages.Edited;
import sibarum.distinctions.core.EditorMessages.Flush;
import sibarum.distinctions.core.EditorMessages.FrontTab;
import sibarum.distinctions.core.EditorMessages.Open;
import sibarum.distinctions.core.EditorMessages.Quit;
import sibarum.distinctions.core.EditorMessages.Retitle;
import sibarum.distinctions.core.EditorMessages.Save;
import sibarum.distinctions.core.EditorMessages.SaveFailed;
import sibarum.distinctions.core.EditorMessages.Status;
import sibarum.distinctions.core.FileMessages.Create;
import sibarum.distinctions.core.FileMessages.Created;
import sibarum.distinctions.core.FileMessages.FileRead;
import sibarum.distinctions.core.FileMessages.Find;
import sibarum.distinctions.core.FileMessages.Found;
import sibarum.distinctions.core.FileMessages.Kind;
import sibarum.distinctions.core.FileMessages.Read;
import sibarum.distinctions.core.FileMessages.Why;
import sibarum.distinctions.core.FileMessages.Write;
import sibarum.distinctions.core.FileMessages.Written;
import sibarum.distinctions.core.NavigatorMessages.Go;
import sibarum.distinctions.core.NavigatorMessages.ShowFolder;
import sibarum.distinctions.core.SessionMessages.Recall;
import sibarum.distinctions.core.SessionMessages.Recalled;
import sibarum.distinctions.core.SessionMessages.Remember;
import dev.vexelray.runtime.core.Answer;
import dev.vexelray.runtime.core.Ask;
import dev.vexelray.framework.core.CloseAnswer;
import dev.vexelray.framework.core.CloseRequested;
import dev.vexelray.framework.core.WindowOpened;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sibarum.atchung.Atchung;
import sibarum.atchung.Chain;
import sibarum.atchung.Fatal;
import sibarum.atchung.HandClock;
import sibarum.atchung.Inbox;
import sibarum.atchung.Ledger;
import sibarum.atchung.Step;
import sibarum.atchung.TimedOut;
import sibarum.atchung.Tick;
import sibarum.atchung.Topic;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The controller, alone: no window and no jobs. The {@link Editor} owns an inbox on a tick of this test's, as it will
 * own one on the framework's, and each test publishes what the view or a job would and runs the tick, then reads what
 * the editor sent. The jobs' replies are published by hand, which is what makes the interesting orders (a write that
 * fails, an answer to a question already answered) as easy to test as the common one.
 *
 * <p>What the person does reaches the editor as a flow's step ({@code -gui}'s {@code EditorFlows} and
 * {@code NavigatorFlows}), which this module cannot see. So this test does what the generated wiring does: it declares
 * those steps on the ledger's builder before handing it to the editor, each on a topic of the test's own
 * ({@link #OPEN}, {@link #SAVE}, ...), and runs closing tabs and quitting as chains of the same steps, link for link
 * with the flows after their read. A change to one of those flows is made here too. What the read gives, which tabs
 * are unsaved, is the view's to say: here it is {@link #dirty}, what the test has made unsaved.
 *
 * <p>The close tests are the witness of {@code docs/plans/chains.md}: closing a document with unsaved work is one
 * run, from what asks to its end, whichever way the person answers.
 */
class EditorTest {

    // What the flows hand the editor's steps, each on a topic of this test's: the wiring's are the flows' own.
    private static final Topic<Open> OPEN = Topic.edge(Open.class);
    private static final Topic<Go> GO = Topic.edge(Go.class);
    private static final Topic<Edited> EDITED = Topic.edge(Edited.class);
    private static final Topic<Save> SAVE = Topic.edge(Save.class);
    private static final Topic<Close> CLOSE = Topic.edge(Close.class);
    private static final Topic<Quit> QUIT = Topic.edge(Quit.class);

    @TempDir
    Path dir;

    private Fatal previous;
    private Atchung bus;
    private Tick tick;
    private HandClock clock;
    private Editor editor;
    /** Everything the editor sent, in order. */
    private final List<Object> sent = new ArrayList<>();
    /** The tabs the view would say are unsaved: what the test made so. */
    private final List<Long> dirty = new ArrayList<>();

    @BeforeEach
    void build() {
        previous = Atchung.fatal();
        Atchung.onFatal(Fatal.THROW);
        bus = Atchung.create();
        clock = new HandClock(bus);
        // Time is the test's: a bound is kept by this clock, and a default bound that runs out fails the test.
        tick = bus.tick(null).alarm(clock).whenOverdue(Tick.Overdue.FAIL);
        editor = editor(tick.inbox("editor"));
        Inbox heard = tick.inbox("heard");
        for (Topic<?> t : List.of(NavigatorMessages.SHOW_FOLDER_TOPIC, EditorMessages.ADD_TAB_TOPIC, EditorMessages.FRONT_TAB_TOPIC,
                EditorMessages.CLOSE_TABS_TOPIC, EditorMessages.RETITLE_TOPIC, EditorMessages.CAPTION_TOPIC, EditorMessages.STATUS_TOPIC,
                Ask.TOPIC, EditorMessages.FLUSH_TOPIC, EditorMessages.SAVE_FAILED_TOPIC, CloseAnswer.TOPIC,
                FileMessages.READ_TOPIC, FileMessages.WRITE_TOPIC, FileMessages.FIND_TOPIC, FileMessages.CREATE_TOPIC,
                SessionMessages.RECALL_TOPIC, SessionMessages.REMEMBER_TOPIC)) {
            listen(heard, t);
        }
    }

    /**
     * The editor, as the generated wiring builds it: its ledger's builder from {@code INITIAL}, with the flows'
     * steps on it; then closing tabs, which {@code EditorFlows.closing} runs after its read, and
     * quitting, which it does too.
     */
    private static Editor editor(Inbox inbox) {
        Ledger.Builder<Editor.State> b = Ledger.of(Editor.State.INITIAL);
        b.on(OPEN, b.step("flow.open", Editor::open))
                .on(GO, b.step("flow.go", Editor::go))
                .on(EDITED, b.step("flow.edited", Editor::edited))
                .on(SAVE, b.step("flow.save", Editor::save));
        Step<Editor.State, Close> closeAsked = b.step("flow.closeAsked", Editor::closeAsked);
        Step<Editor.State, Quit> quitAsked = b.step("flow.quitAsked", Editor::quitAsked);
        Step<Editor.State, Editor.Unsaved> ask = b.step("flow.ask", Editor::ask);
        Step<Editor.State, Editor.Confirmed> saveThem = b.step("flow.saveThem", Editor::saveThem);
        Step<Editor.State, Editor.Declined> discard = b.step("flow.discard", Editor::discard);
        Step<Editor.State, Editor.Ready> finish = b.step("flow.finish", Editor::finish);
        Step<Editor.State, Editor.Stop> stop = b.step("flow.stop", Editor::stop);
        Step<Editor.State, TimedOut> late = b.step("flow.late", Editor::late);
        Editor editor = new Editor(inbox, b);
        Ledger<Editor.State> ledger = b.built();
        for (Chain.Builder<Editor.State, ?> run : List.of(Chain.start("close tabs", ledger, closeAsked).on(CLOSE),
                Chain.start("quit", ledger, quitAsked).on(QUIT))) {
            run.then(Editor.Unsaved.class, ledger, ask)
                    .then(Editor.Confirmed.class, ledger, saveThem)
                    .or(Editor.Declined.class, ledger, discard)
                    .or(Editor.Cancelled.class, ledger, stop)
                    .then(Editor.Ready.class, ledger, finish)
                    .or(Editor.Failed.class, ledger, stop)
                    .or(TimedOut.class, ledger, late)
                    .build();
        }
        return editor;
    }

    @AfterEach
    void restoreTheFatalPolicy() {
        Atchung.onFatal(previous);
    }

    private <T> void listen(Inbox heard, Topic<T> topic) {
        heard.subscribe(topic, sent::add, 256);
    }

    /** Publish {@code message} as its sender would, and run the tick until nothing is left to deliver. */
    private <T> void tell(Topic<T> topic, T message) {
        bus.publish(topic, message);
        tick.run(System.nanoTime() + 60_000_000_000L);
    }

    /** What was sent of one kind, in order, and forget everything sent so far. */
    private <T> List<T> took(Class<T> kind) {
        List<T> out = sent.stream().filter(kind::isInstance).map(kind::cast).toList();
        sent.clear();
        return out;
    }

    private Path file(String name) {
        return dir.resolve(name).toAbsolutePath().normalize();
    }

    /** Open {@code name} as the reader would answer it, and return the new tab's id. */
    private long opened(String name, String text) {
        Path file = file(name);
        tell(OPEN, new Open(file, true));
        assertEquals(List.of(new Read(file, Why.OPEN, true)), took(Read.class));
        tell(FileMessages.FILE_READ_TOPIC, new FileRead(file, Why.OPEN, true, text, false, "", ""));
        List<AddTab> added = took(AddTab.class);
        assertEquals(1, added.size());
        return added.getFirst().id();
    }

    /** Open {@code name} and type into it. */
    private long unsaved(String name) {
        long id = opened(name, name);
        tell(EDITED, new Edited(id, true));
        dirty.add(id);
        sent.clear();
        return id;
    }

    /** Close these tabs, as the view asks it: with which of them it holds unsaved work in. */
    private void close(Long... tabs) {
        tell(CLOSE, new Close(List.of(tabs), dirty.stream().filter(List.of(tabs)::contains).toList()));
    }

    /** The framework asks whether {@code window} may close, and the view says what is unsaved. */
    private void quit(String window, long ticket) {
        tell(QUIT, new Quit(new CloseRequested(window, ticket), dirty));
    }

    // ------------------------------------------------------------------ opening

    @Test
    void openingReadsTheFileThenAddsATabInFront() {
        Path file = file("a.txt");
        tell(OPEN, new Open(file, true));
        assertEquals(List.of(new Read(file, Why.OPEN, true)), took(Read.class));
        tell(FileMessages.FILE_READ_TOPIC, new FileRead(file, Why.OPEN, true, "hello", false, "", ""));
        assertTrue(sent.contains(new AddTab(1, file, "hello", true)));
        assertTrue(sent.contains(new Caption("a.txt")));
        assertTrue(sent.contains(new Status("Opened a.txt", false)));
    }

    @Test
    void openingAnOpenFileFrontsItRatherThanReadingItAgain() {
        long a = opened("a.txt", "a");
        opened("b.txt", "b");
        tell(OPEN, new Open(dir.resolve("a.txt"), true));
        assertEquals(List.of(new FrontTab(a, true)), took(FrontTab.class));
        assertTrue(took(Read.class).isEmpty());
    }

    @Test
    void aSecondClickWhileTheFirstIsBeingReadReadsNothingMore() {
        Path file = file("a.txt");
        tell(OPEN, new Open(file, true));
        tell(OPEN, new Open(file, true));
        assertEquals(1, took(Read.class).size());
    }

    @Test
    void aFileThatCannotBeOpenedIsRefusedOnTheStatusLine() {
        Path blob = file("blob.bin");
        tell(OPEN, new Open(blob, true));
        tell(FileMessages.FILE_READ_TOPIC, new FileRead(blob, Why.OPEN, true, "", false, "", "it is binary"));
        assertTrue(sent.contains(new Status("Could not open blob.bin: it is binary", true)));
        assertTrue(took(AddTab.class).isEmpty());
        tell(OPEN, new Open(blob, true));
        assertEquals(1, took(Read.class).size(), "a refusal does not leave the file marked as being read");
    }

    @Test
    void goingUnsavedRetitlesTheTabAndTheCaption() {
        long a = opened("a.txt", "a");
        tell(EDITED, new Edited(a, true));
        assertTrue(sent.contains(new Retitle(a, "• a.txt")));
        assertTrue(sent.contains(new Caption("• a.txt")));
    }

    @Test
    void thePathBarCreatesANameThatIsNotThereYetInTheFolderShown() {
        tell(SessionMessages.RECALLED_TOPIC, new Recalled(Optional.of(dir), List.of(), Optional.empty(), List.of(), dir));
        tell(FileMessages.FOUND_TOPIC, new Found(dir, Why.RESTORE_FOLDER, Kind.FOLDER));
        sent.clear();
        tell(GO, new Go("new.txt"));
        Path wanted = file("new.txt");
        assertEquals(List.of(new Find(wanted, Why.GO)), took(Find.class));
        tell(FileMessages.FOUND_TOPIC, new Found(wanted, Why.GO, Kind.NEW));
        assertEquals(List.of(new Create(wanted)), took(Create.class));
        tell(FileMessages.CREATED_TOPIC, new Created(wanted, true, ""));
        assertTrue(sent.contains(new ShowFolder(dir)), "the folder is listed again");
        List<AddTab> added = took(AddTab.class);
        assertEquals(1, added.size());
        tell(SAVE, new Save(added.getFirst().id(), "x", true));
        assertTrue(took(Write.class).getFirst().crlf(), "a new file has the line endings its job said");
    }

    // ------------------------------------------------------------------ closing: the witness

    @Test
    void closingASavedTabClosesItWithoutAsking() {
        long a = opened("a.txt", "a");
        close(a);
        assertEquals(List.of(new CloseTabs(List.of(a))), sent.stream().filter(CloseTabs.class::isInstance).toList());
        assertTrue(took(Ask.class).isEmpty());
        assertTrue(editor.state().closings().isEmpty(), "nothing is left waiting");
    }

    @Test
    void closingAnUnsavedTabAsksAndNothingClosesWhileThePersonDecides() {
        long a = unsaved("a.txt");
        close(a);
        Ask ask = took(Ask.class).getFirst();
        assertEquals("Unsaved changes", ask.title());
        assertEquals("Save the changes to a.txt before closing it?", ask.message());
        assertEquals(List.of("Save", "Don't save", "Cancel"), ask.buttons(), "default first, cancel last");
        assertEquals(1, editor.state().closings().size());
        assertTrue(editor.state().doc().entry(a) != null, "the tab is still open");
    }

    @Test
    void dontSaveClosesWithoutWriting() {
        long a = unsaved("a.txt");
        close(a);
        tell(Answer.TOPIC, took(Ask.class).getFirst().answer(1));
        assertTrue(sent.contains(new CloseTabs(List.of(a))));
        assertTrue(took(Write.class).isEmpty(), "Don't save does not save");
        assertTrue(editor.state().closings().isEmpty());
    }

    @Test
    void saveWritesThenClosesOnceTheWriteHasLanded() {
        long a = unsaved("a.txt");
        close(a);
        tell(Answer.TOPIC, took(Ask.class).getFirst().answer(0));
        assertEquals(List.of(new Flush(List.of(a))), took(Flush.class));
        tell(SAVE, new Save(a, "typed", true));
        Write w = took(Write.class).getFirst();
        assertEquals("typed", w.text());
        assertTrue(editor.state().doc().entry(a) != null, "nothing closes before the write lands");
        tell(FileMessages.WRITTEN_TOPIC, new Written(a, w.path(), ""));
        assertTrue(sent.contains(new CloseTabs(List.of(a))));
        assertTrue(editor.state().closings().isEmpty());
    }

    @Test
    void cancelClosesNothingAndForgetsTheQuestion() {
        long a = unsaved("a.txt");
        close(a);
        Ask question = took(Ask.class).getFirst();
        tell(Answer.TOPIC, question.answer(2));
        assertTrue(took(CloseTabs.class).isEmpty());
        assertTrue(editor.state().closings().isEmpty());
        tell(Answer.TOPIC, question.answer(1));
        assertTrue(took(CloseTabs.class).isEmpty(), "an answer to a question no longer asked does nothing");
    }

    @Test
    void severalTabsAreOneMessageAndOneQuestionAboutTheUnsavedOnes() {
        long a = opened("a.txt", "a");
        long b = unsaved("b.txt");
        long c = unsaved("c.txt");
        close(a, b, c);
        List<Ask> asked = took(Ask.class);
        assertEquals(1, asked.size());
        assertEquals("2 files have unsaved changes: b.txt, c.txt.", asked.getFirst().message());
        tell(Answer.TOPIC, asked.getFirst().answer(1));
        assertEquals(List.of(new CloseTabs(List.of(a, b, c))), took(CloseTabs.class));
    }

    @Test
    void aSecondAnswerWhileTheSavesAreUnderWayChangesNothing() {
        long a = unsaved("a.txt");
        close(a);
        Ask question = took(Ask.class).getFirst();
        tell(Answer.TOPIC, question.answer(0));
        tell(Answer.TOPIC, question.answer(1));
        assertTrue(took(CloseTabs.class).isEmpty(), "the run waits on the write, not on another answer");
    }

    // ------------------------------------------------------------------ quitting: the same chain, another way in

    @Test
    void quittingWithNothingUnsavedProceedsWithoutAsking() {
        opened("a.txt", "a");
        quit(CloseRequested.MAIN, 7);
        assertEquals(List.of(new CloseAnswer(7, true)), sent.stream().filter(CloseAnswer.class::isInstance).toList());
        assertTrue(took(Ask.class).isEmpty());
    }

    @Test
    void saveAllThenQuitProceedsOnceEveryWriteHasLanded() {
        long a = unsaved("a.txt");
        long c = unsaved("c.txt");
        quit(CloseRequested.MAIN, 9);
        Ask ask = took(Ask.class).getFirst();
        assertEquals("Quit with unsaved changes?", ask.title());
        tell(Answer.TOPIC, ask.answer(0));
        assertEquals(List.of(new Flush(List.of(a, c))), took(Flush.class));

        tell(SAVE, new Save(a, "1a", true));
        tell(SAVE, new Save(c, "2c", true));
        List<Write> writes = took(Write.class);
        assertEquals(List.of("1a", "2c"), writes.stream().map(Write::text).toList());
        tell(FileMessages.WRITTEN_TOPIC, new Written(a, writes.get(0).path(), ""));
        assertTrue(took(CloseAnswer.class).isEmpty(), "one of two has landed");
        tell(FileMessages.WRITTEN_TOPIC, new Written(c, writes.get(1).path(), ""));
        assertEquals(List.of(new CloseAnswer(9, true)), took(CloseAnswer.class));
        assertTrue(editor.state().doc().entry(a) != null, "a quit closes the window, not the tabs");
    }

    @Test
    void aWriteThatFailsCancelsTheQuitAndSaysWhy() {
        long a = unsaved("a.txt");
        quit(CloseRequested.MAIN, 3);
        tell(Answer.TOPIC, took(Ask.class).getFirst().answer(0));
        tell(SAVE, new Save(a, "x", true));
        Write w = took(Write.class).getFirst();
        tell(FileMessages.WRITTEN_TOPIC, new Written(a, w.path(), "disk full"));
        assertTrue(sent.contains(new SaveFailed(a)));
        assertTrue(sent.contains(new Status("Could not save a.txt: disk full", true)));
        assertEquals(List.of(new CloseAnswer(3, false)), took(CloseAnswer.class));
        assertTrue(editor.state().closings().isEmpty());
    }

    @Test
    void theQuestionWaitsForThePersonHoweverLongTheyTake() {
        long a = unsaved("a.txt");
        close(a);
        Ask question = took(Ask.class).getFirst();
        clock.advance(Duration.ofHours(1));
        tell(Answer.TOPIC, question.answer(1));
        assertEquals(List.of(new CloseTabs(List.of(a))), took(CloseTabs.class), "Don't save, an hour later, still closed it");
    }

    @Test
    void savesThatNeverLandStopTheQuitAfterTheDefaultBoundAndSaySo() {
        tick.whenOverdue(Tick.Overdue.TRACE);   // the default running out is what this test is about
        long a = unsaved("a.txt");
        quit(CloseRequested.MAIN, 5);
        tell(Answer.TOPIC, took(Ask.class).getFirst().answer(0));
        tell(SAVE, new Save(a, "x", true));
        Write w = took(Write.class).getFirst();

        clock.advance(Tick.DEFAULT_BOUND);
        tick.run(System.nanoTime() + 60_000_000_000L);

        assertTrue(sent.contains(new Status("Saving took too long, so nothing was closed", true)));
        assertEquals(List.of(new CloseAnswer(5, false)), took(CloseAnswer.class), "the window stays");
        assertTrue(editor.state().closings().isEmpty());
        tell(FileMessages.WRITTEN_TOPIC, new Written(a, w.path(), ""));
        assertTrue(took(CloseAnswer.class).isEmpty(), "the write that landed late answered nothing a second time");
    }

    /**
     * The editor hears of an edit a round trip after it, so a quit in that moment finds its own marks clean. It asks
     * about what the view says, which is the keystroke: a quit then still asks, and the edit is not lost.
     */
    @Test
    void aQuitRightAfterAKeystrokeAsksAboutItBeforeTheEditorHasHeard() {
        long a = opened("a.txt", "a");
        dirty.add(a);   // typed, and the editing flow has not stepped the editor yet
        quit(CloseRequested.MAIN, 6);
        assertEquals("Quit with unsaved changes?", took(Ask.class).getFirst().title());
        assertTrue(took(CloseAnswer.class).isEmpty(), "nothing answered before the person did");
    }

    /** The same for closing the tab: it asks, rather than closing the keystroke away. */
    @Test
    void closingRightAfterAKeystrokeAsksAboutItBeforeTheEditorHasHeard() {
        long a = opened("a.txt", "a");
        dirty.add(a);
        close(a);
        assertEquals("Unsaved changes", took(Ask.class).getFirst().title());
        assertTrue(editor.state().doc().entry(a) != null, "the tab is still open");
    }

    @Test
    void cancellingAQuitKeepsTheWindow() {
        unsaved("a.txt");
        quit(CloseRequested.MAIN, 4);
        tell(Answer.TOPIC, took(Ask.class).getFirst().answer(2));
        assertEquals(List.of(new CloseAnswer(4, false)), took(CloseAnswer.class));
    }

    @Test
    void anotherWindowClosesWithoutAskingWhateverIsUnsaved() {
        unsaved("a.txt");
        quit("about", 5);
        assertEquals(List.of(new CloseAnswer(5, true)), took(CloseAnswer.class));
        assertTrue(took(Ask.class).isEmpty(), "closing the About window asked about the editor's files");
        assertTrue(editor.state().closings().isEmpty());
    }

    // ------------------------------------------------------------------ the session

    /** The tabs come back as they were: one file asked for at a time, the next when the last is answered. */
    @Test
    void theSessionComesBackInOrderAndIsRememberedOnlyAfterwards() {
        Path a = file("a.txt");
        Path b = file("b.txt");
        tell(WindowOpened.TOPIC, new WindowOpened("about"));
        assertTrue(took(Recall.class).isEmpty(), "another window opening brought the session back");
        tell(WindowOpened.TOPIC, new WindowOpened(CloseRequested.MAIN));
        assertEquals(List.of(new Recall()), took(Recall.class));

        tell(SessionMessages.RECALLED_TOPIC, new Recalled(Optional.of(dir), List.of(a, b), Optional.of(a), List.of(), dir));
        assertEquals(List.of(new Find(dir, Why.RESTORE_FOLDER)), took(Find.class));
        tell(FileMessages.FOUND_TOPIC, new Found(dir, Why.RESTORE_FOLDER, Kind.FOLDER));
        assertEquals(List.of(new Read(a, Why.RESTORE_FILE, true)), took(Read.class), "only the first file");
        tell(FileMessages.FILE_READ_TOPIC, new FileRead(a, Why.RESTORE_FILE, true, "a", false, "", ""));
        assertFalse(sent.stream().anyMatch(Remember.class::isInstance), "nothing is remembered mid-restore");
        assertEquals(List.of(new Read(b, Why.RESTORE_FILE, true)), took(Read.class));
        tell(FileMessages.FILE_READ_TOPIC, new FileRead(b, Why.RESTORE_FILE, true, "b", false, "", ""));
        assertEquals(1, sent.stream().filter(FrontTab.class::isInstance).count(),
                "the remembered front comes back to the front");
        assertEquals(List.of(new Remember(Optional.of(dir), List.of(a, b), Optional.of(a))), took(Remember.class));
    }

    @Test
    void anUnchangedSessionIsNotRememberedTwice() {
        tell(SessionMessages.RECALLED_TOPIC, new Recalled(Optional.empty(), List.of(), Optional.empty(), List.of(), dir));
        assertEquals(1, took(Remember.class).size());
        tell(FileMessages.FOUND_TOPIC, new Found(dir, Why.GO, Kind.FOLDER));
        assertTrue(took(Remember.class).isEmpty(), "the same folder again is the same session");
    }
}
