package sibarum.distinctions;

import sibarum.distinctions.core.Editor;
import sibarum.distinctions.core.Editor.Cancelled;
import sibarum.distinctions.core.Editor.Confirmed;
import sibarum.distinctions.core.Editor.Declined;
import sibarum.distinctions.core.Editor.Failed;
import sibarum.distinctions.core.Editor.Ready;
import sibarum.distinctions.core.Editor.State;
import sibarum.distinctions.core.Editor.Unsaved;
import sibarum.distinctions.core.EditorMessages.Close;
import sibarum.distinctions.core.EditorMessages.Edited;
import sibarum.distinctions.core.EditorMessages.Flush;
import sibarum.distinctions.core.EditorMessages.Fronted;
import sibarum.distinctions.core.EditorMessages.Quit;
import sibarum.distinctions.core.EditorMessages.Save;
import sibarum.distinctions.core.EditorMessages.Saves;
import sibarum.distinctions.core.MarkText;
import sibarum.distinctions.core.MarkdownMessages.Mark;
import sibarum.distinctions.core.MarkdownMessages.Marked;
import dev.vexelray.framework.core.CloseRequested;
import dev.vexelray.gui.widget.Tabs;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.runtime.api.Flow;
import dev.vexelray.runtime.api.Flows;
import dev.vexelray.runtime.api.Gives;
import dev.vexelray.runtime.api.Retrigger;
import sibarum.atchung.TimedOut;

import java.nio.file.Path;

/**
 * The editor's interactions, each a flow: the tab bar, the documents, the keyboard's commands, and a close's saves.
 * Read top to bottom, each is the whole of what one gesture does, every step named, with where it runs: on the view
 * ({@code read}, {@code tell}), on the editor's ledger ({@code step}), or on a job's lane ({@code work}). The
 * Inspector shows each run as one interaction. The navigator's are in {@link NavigatorFlows}.
 *
 * <p>A flow starts on a widget by its address, {@code "<tree>.<widget>"}, so no part asks which widget a message is
 * about; the documents are one family, {@code main.buffer.*}, with a run per document ({@code keyedByAddress}). A
 * step here is a two-line adapter, a static method of what it runs on and what came before.
 *
 * <p>Each flow says what a second trigger does while a run is open: {@code RESTART} for a state the widget folds to its
 * latest (the tab in front, a document's text), where only the latest matters; {@code MANY} for things that happened
 * (a menu's choice, a key), each its own run.
 */
@Flows
final class EditorFlows {

    /** The main window's tree: every address below is in it. */
    static final String MAIN = "main.";
    /** The tab bar. */
    static final String DOCUMENTS = MAIN + Workspace.NAME;
    /** Every document's text field, one run each. */
    static final String DOCUMENT = MAIN + Buffer.BUFFER + "*";
    /** What the framework asks {@link #closing} by, as it asks a part by its name: the editor's quit. */
    static final String QUIT = "editor.quit";

    private EditorFlows() {
    }

    /** What a tab menu's Reveal asks: unfold the tree to the tab's file. Told on the view, which knows the tree. */
    record Reveal(Path file, String name) {
    }

    /**
     * <b>A tab comes to the front</b>, by a click or Ctrl+Tab: the status line shows where its caret is, and the editor
     * hears which file is in front (the caption, the session to remember).
     */
    static Flow fronting() {
        return Flow.on(Tabs.Selected.class, DOCUMENTS)
                .then(Tabs.Selected.class, Flow.read(View.class, EditorFlows::frontOf))
                .then(Fronted.class, Flow.tell(View.class, EditorFlows::position))
                .then(Fronted.class, Flow.step(State.class, Editor::fronted))
                .retrigger(Retrigger.RESTART);
    }

    /**
     * <b>Saving and closing</b>, whichever way they are asked: the tab menu (save the tab, close it, the others or all
     * of them, or reveal its file), a key (Ctrl+S, Ctrl+W), or a window's close, which for the main window is the quit.
     * The first link reads from the view what each asks of the editor, and the rest is written once: a close asks
     * first if anything is unsaved, and waits on the person, then on the saves.
     *
     * <p>A key that asks the editor nothing ends its run at the read; {@link #viewCommands} does it. The framework asks
     * a window's close of this flow by its address ({@link #QUIT}) and waits for the editor's answer. The view says
     * which tabs are unsaved as it is asked, so a quit a moment after a keystroke still asks about it. Each is its own
     * run ({@code MANY}); the gate asks one window's close at a time.
     */
    static Flow closing() {
        return Flow.on(Tabs.Chosen.class, DOCUMENTS).orOn(Intent.class).orOn(CloseRequested.class, QUIT)
                .then(Tabs.Chosen.class, Flow.read(View.class, EditorFlows::chosen))
                .or(Intent.class, Flow.read(View.class, EditorFlows::asks))
                .or(CloseRequested.class, Flow.read(View.class, EditorFlows::unsavedAtClose))
                .then(Save.class, Flow.step(State.class, Editor::save))
                .or(Close.class, Flow.step(State.class, Editor::closeAsked))
                .or(Quit.class, Flow.step(State.class, Editor::quitAsked))
                .or(Reveal.class, Flow.tell(View.class, EditorFlows::reveal))
                .then(Unsaved.class, Flow.step(State.class, Editor::ask))
                .then(Confirmed.class, Flow.step(State.class, Editor::saveThem))
                .or(Declined.class, Flow.step(State.class, Editor::discard))
                .or(Cancelled.class, Flow.step(State.class, Editor::stop))
                .then(Ready.class, Flow.step(State.class, Editor::finish))
                .or(Failed.class, Flow.step(State.class, Editor::stop))
                .or(TimedOut.class, Flow.step(State.class, Editor::late))
                .retrigger(Retrigger.MANY);
    }

    /**
     * <b>A command for the view alone</b>: the next or previous tab, the path bar or the tree, zoom. Told on the view,
     * and nothing else in the run, so it runs on the view's own queue, in the frame the key arrived.
     */
    static Flow viewCommands() {
        return Flow.on(Intent.class)
                .then(Intent.class, Flow.tell(View.class, EditorFlows::act))
                .retrigger(Retrigger.MANY);
    }

    /**
     * <b>A close saves first</b>: the editor asks for the unsaved tabs' texts ({@link Flush}), the view hands them
     * over, each marked saved as it is taken, and the editor writes them.
     */
    static Flow flushing() {
        return Flow.on(Flush.class)
                .then(Flush.class, Flow.read(View.class, EditorFlows::textsOf))
                .then(Saves.class, Flow.step(State.class, Editor::saves))
                .retrigger(Retrigger.MANY);
    }

    /**
     * <b>Typing in a document</b>: the editor hears whether it is unsaved now, which titles its tab. Told on every
     * change, so a run a newer change cuts loses nothing: the newest says what is true.
     */
    static Flow editing() {
        return Flow.on(TextField.Changed.class, DOCUMENT).keyedByAddress()
                .then(TextField.Changed.class, Flow.read(View.class, EditorFlows::unsavedOf))
                .then(Edited.class, Flow.step(State.class, Editor::edited))
                .retrigger(Retrigger.RESTART);
    }

    /**
     * <b>A Markdown document's colours</b>, worked out off the GUI thread by {@link MarkText} after each change. A
     * newer change cuts the run for the text before it, whose colours would be on the wrong characters.
     */
    static Flow colouring() {
        return Flow.on(TextField.Changed.class, DOCUMENT).keyedByAddress()
                .then(TextField.Changed.class, Flow.read(View.class, EditorFlows::mark))
                .then(Mark.class, Flow.work(MarkText.class))
                .then(Marked.class, Flow.tell(View.class, EditorFlows::marked))
                .retrigger(Retrigger.RESTART);
    }

    /** <b>The caret moves</b>: the status line says where, for the document in front. */
    static Flow caretMoving() {
        return Flow.on(TextField.Caret.class, DOCUMENT).keyedByAddress()
                .then(TextField.Caret.class, Flow.tell(View.class, EditorFlows::caret))
                .retrigger(Retrigger.RESTART);
    }

    // ------------------------------------------------------------------ the steps: read from the view

    static Fronted frontOf(View view, Tabs.Selected m) {
        return view.frontedAt(m.index());
    }

    @Gives({Save.class, Close.class, Reveal.class})
    static Object chosen(View view, Tabs.Chosen m) {
        return m.item() instanceof Integer index ? view.chosen(m.action(), index) : null;
    }

    @Gives({Save.class, Close.class})
    static Object asks(View view, Intent intent) {
        return intent.command().asks(view);
    }

    static Quit unsavedAtClose(View view, CloseRequested m) {
        return view.quit(m);
    }

    static Saves textsOf(View view, Flush m) {
        return view.saves(m);
    }

    static Edited unsavedOf(View view, TextField.Changed m) {
        return view.edited(m.field());
    }

    static Mark mark(View view, TextField.Changed m) {
        return view.mark(m.field(), m.text(), m.version());
    }

    // ------------------------------------------------------------------ the steps: told on the view

    static void position(View view, Fronted f) {
        view.position(f);
    }

    static void reveal(View view, Reveal r) {
        view.reveal(r.file(), r.name());
    }

    static void act(View view, Intent intent) {
        intent.command().on(view);
    }

    static void marked(View view, Marked m) {
        view.marked(m);
    }

    static void caret(View view, TextField.Caret m) {
        view.caret(m.field(), m.line(), m.column());
    }
}
