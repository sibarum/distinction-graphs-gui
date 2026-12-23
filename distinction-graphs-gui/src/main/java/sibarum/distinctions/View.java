package sibarum.distinctions;

import sibarum.distinctions.Intent.Command;
import sibarum.distinctions.core.EditorMessages.AddTab;
import sibarum.distinctions.core.EditorMessages.Caption;
import sibarum.distinctions.core.EditorMessages.Close;
import sibarum.distinctions.core.EditorMessages.CloseTabs;
import sibarum.distinctions.core.EditorMessages.Edited;
import sibarum.distinctions.core.EditorMessages.Flush;
import sibarum.distinctions.core.EditorMessages.FrontTab;
import sibarum.distinctions.core.EditorMessages.Fronted;
import sibarum.distinctions.core.EditorMessages.Open;
import sibarum.distinctions.core.EditorMessages.Quit;
import sibarum.distinctions.core.EditorMessages.Retitle;
import sibarum.distinctions.core.EditorMessages.Save;
import sibarum.distinctions.core.EditorMessages.SaveFailed;
import sibarum.distinctions.core.EditorMessages.Saves;
import sibarum.distinctions.core.EditorMessages.Status;
import sibarum.distinctions.core.MarkdownMessages.Mark;
import sibarum.distinctions.core.MarkdownMessages.Marked;
import sibarum.distinctions.core.NavigatorMessages.Listed;
import sibarum.distinctions.core.NavigatorMessages.ShowFolder;
import dev.vexelray.framework.core.CloseRequested;
import dev.vexelray.runtime.api.Subscribe;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.keymap.Keymap;
import dev.vexelray.gui.widget.TreeView;
import sibarum.atchung.Sender;
import sibarum.tactroller.api.Key;
import sibarum.tactroller.api.Modifier;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The view: what the editor decided, shown, and what the person did, read or told when a flow asks. A {@code @View},
 * so it runs on the GUI thread, in each frame's widget tick (threading.md, T7.4).
 *
 * <h2>It decides nothing, and it handles no gesture</h2>
 *
 * <p>Every decision is the {@code Editor}'s, in {@code -core}: whether a file is already open, what a typed path names,
 * whether closing needs a question. And every gesture is a flow ({@link EditorFlows}, {@link NavigatorFlows}): it
 * starts on the widget by its address, so this view never asks which of its widgets a message is about, and it names
 * every step it takes. A flow comes here for two things only:
 *
 * <ul>
 *   <li><b>To read</b> what only the view knows: which tab is at an index, a document's text, whether a row of the
 *       tree is a folder. A read answers at once, in the view's tick, and the run goes on with it. It may keep the
 *       view's own books as it answers (a document's text is marked saved as it is handed to a save, so typing after
 *       it stays unsaved), and it changes nothing on screen.</li>
 *   <li><b>To tell</b> it something to show: the caret's place, a level of the tree, a document's colours.</li>
 * </ul>
 *
 * <p>Those methods are package-private, and each flow's steps are the two-line adapters that call them.
 *
 * <h2>What the editor says, it hears as messages</h2>
 *
 * <p>The {@code @Subscribe} methods below are what the editor tells the view (a tab to add, a title, the status line),
 * drained on the GUI thread after input is dispatched and before layout. They show; none of them answers.
 *
 * <h2>Chords are declared, not handled</h2>
 *
 * <p>A chord names the {@link Intent} it sends ({@link #commands}); the dispatcher sends it, nothing of the
 * application's runs at the moment of the key, and a flow takes it from there (T7.5). That sender is the declaration
 * the keymap is given, and the view sends nothing else.
 *
 * <h2>Slow work is a job</h2>
 *
 * <p>Reading a folder for the tree and colouring a Markdown file are the jobs' ({@code ListFolder},
 * {@code MarkText}), each a step of the flow that asks: its time is the frame's.
 */
@dev.vexelray.runtime.api.View
final class View {

    private final Gui gui;
    private final Ui ui;
    private final Workspace ws;
    private final Navigator nav;

    View(Gui gui, Keymap keys, Ui ui, Sender<Intent> intents) {
        this.gui = gui;
        this.ui = ui;
        this.ws = ui.workspace();
        this.nav = ui.navigator();
        commands(keys, intents);
    }

    /**
     * Every command the keyboard reaches, as a declaration: a stable id, what the person calls it, the chords it starts
     * with, and the {@link Intent} it sends. The chords are the person's to change from here: the framework's key
     * button in the title bar lists these, and a rebind moves the claim without this view hearing of it. So a chord is
     * never written anywhere else, and the id is the part to keep stable, since it is what the person's changes are
     * stored under. Chords a text field leaves alone, so a focused field never needs to outrank them. Zoom is here too:
     * which chord zooms, or whether zooming exists at all, is the application's to say; how far it goes is
     * {@code Appearance.ZoomRange}, the framework's.
     */
    private static void commands(Keymap keys, Sender<Intent> intents) {
        command(keys, intents, "file.save", "Save", Command.SAVE_FRONT, Shortcut.of(Key.S, Modifier.CONTROL));
        command(keys, intents, "tab.close", "Close tab", Command.CLOSE_FRONT, Shortcut.of(Key.W, Modifier.CONTROL));
        command(keys, intents, "tab.next", "Next tab", Command.NEXT_TAB,
                Shortcut.of(Key.TAB, Modifier.CONTROL), Shortcut.of(Key.PAGE_DOWN, Modifier.CONTROL));
        command(keys, intents, "tab.previous", "Previous tab", Command.PREVIOUS_TAB,
                Shortcut.of(Key.TAB, Modifier.CONTROL, Modifier.SHIFT), Shortcut.of(Key.PAGE_UP, Modifier.CONTROL));
        command(keys, intents, "go.path", "Go to path", Command.FOCUS_PATH, Shortcut.of(Key.L, Modifier.CONTROL));
        command(keys, intents, "go.files", "Go to files", Command.FOCUS_TREE,
                Shortcut.of(Key.E, Modifier.CONTROL, Modifier.SHIFT));
        command(keys, intents, "view.zoom-in", "Zoom in", Command.ZOOM_IN,
                Shortcut.of(Key.EQUAL, Modifier.CONTROL), Shortcut.of(Key.NUMPAD_ADD, Modifier.CONTROL));
        command(keys, intents, "view.zoom-out", "Zoom out", Command.ZOOM_OUT,
                Shortcut.of(Key.MINUS, Modifier.CONTROL), Shortcut.of(Key.NUMPAD_SUBTRACT, Modifier.CONTROL));
        command(keys, intents, "view.zoom-reset", "Reset zoom", Command.ZOOM_RESET,
                Shortcut.of(Key.DIGIT_0, Modifier.CONTROL), Shortcut.of(Key.NUMPAD_0, Modifier.CONTROL));
    }

    private static void command(Keymap keys, Sender<Intent> intents, String id, String label, Command command,
                                Shortcut... chords) {
        keys.action(id, label, chords).sends(intents, new Intent(command));
    }

    // ------------------------------------------------------------------ what the editor says

    @Subscribe
    public void showFolder(ShowFolder m) {
        nav.show(m.path());
    }

    @Subscribe
    public void addTab(AddTab m) {
        ws.add(m.id(), m.path(), m.text(), m.focus());
    }

    @Subscribe
    public void frontTab(FrontTab m) {
        Buffer b = ws.byId(m.id());
        if (b != null) {
            ws.show(b, m.focus());
        }
    }

    @Subscribe
    public void closeTabs(CloseTabs m) {
        for (long id : m.tabs()) {
            ws.close(id);
        }
    }

    /** The last title per tab in the frame: a state topic, so a burst of them is never a backlog. */
    @Subscribe
    public void retitle(Retitle m) {
        ws.retitle(m.id(), m.title());
    }

    @Subscribe
    public void caption(Caption m) {
        ui.caption(m.file());
    }

    @Subscribe
    public void status(Status m) {
        ui.status(m.message(), m.alert());
    }

    /** A write did not land: the document is unsaved whatever its history says. The editor knows already. */
    @Subscribe
    public void saveFailed(SaveFailed m) {
        Buffer b = ws.byId(m.id());
        if (b != null) {
            b.saveFailed();
        }
    }

    // ------------------------------------------------------------------ read by a flow

    /** The tab at {@code index} of the bar, now in front, or null when there is none. */
    Fronted frontedAt(int index) {
        Buffer b = ws.at(index);
        return b == null ? null : new Fronted(b.id);
    }

    /**
     * What one of the tab menu's actions on the tab at {@code index} asks: a {@link Save}, a {@link Close}, a
     * {@link EditorFlows.Reveal}, or null when the tab has gone.
     */
    Object chosen(String action, int index) {
        Buffer b = ws.at(index);
        if (b == null) {
            return null;
        }
        if (action.equals(Workspace.SAVE)) {
            return save(b);
        }
        if (action.equals(Workspace.CLOSE)) {
            return close(List.of(b));
        }
        if (action.equals(Workspace.CLOSE_OTHERS)) {
            List<Buffer> rest = new ArrayList<>(ws.all());
            rest.remove(b);
            return close(rest);
        }
        if (action.equals(Workspace.CLOSE_ALL)) {
            return close(ws.all());
        }
        return action.equals(Workspace.REVEAL) ? new EditorFlows.Reveal(b.path, b.name()) : null;
    }

    /** The front tab's text, to save, or null when nothing is open. */
    Save saveFront() {
        Buffer b = ws.front();
        return b == null ? null : save(b);
    }

    /** The front tab, to close, or null when nothing is open. */
    Close closeFront() {
        Buffer b = ws.front();
        return b == null ? null : close(List.of(b));
    }

    /** A window's close, with the tabs unsaved as it is asked: what the editor's quit asks about. */
    Quit quit(CloseRequested request) {
        return new Quit(request, unsaved(ws.all()));
    }

    /** The texts a close is saving, each marked saved as it is taken; a tab that has gone is said to be. */
    Saves saves(Flush m) {
        List<Save> out = new ArrayList<>(m.tabs().size());
        for (long id : m.tabs()) {
            Buffer b = ws.byId(id);
            out.add(b == null ? new Save(id, "", false) : save(b));
        }
        return new Saves(out);
    }

    /** Whether the document in {@code field} is unsaved now, or null when the field is no document's. */
    Edited edited(String field) {
        Buffer b = ws.byField(field);
        return b == null ? null : new Edited(b.id, b.dirty());
    }

    /** What to ask {@code MarkText} for the document in {@code field}, or null when its colours are current. */
    Mark mark(String field, String text, long version) {
        Buffer b = ws.byField(field);
        return b == null ? null : b.changed(text, version);
    }

    /** What to ask {@code ListFolder} for a level the tree wants, or an empty top when no folder is shown yet. */
    Object wanted(Object parent) {
        Object wanted = nav.wanted(parent);
        return wanted != null ? wanted : nav.nothing();
    }

    /** A file selected in the tree, to open with the keyboard left in the tree; null for a folder. */
    Open selected(Object item) {
        return item instanceof Path p && !nav.isFolder(p) ? new Open(p, false) : null;
    }

    /** The text, taken now and marked saved now: what is written is what the document said when Save was asked for. */
    private static Save save(Buffer b) {
        return new Save(b.id, b.takeForSave(), true);
    }

    /**
     * These tabs, to close in one go, and which of them are unsaved now. This says, and not the editor's marks: the
     * editor hears of an edit a round trip after it, so a close in that moment would find the edit not there yet.
     */
    private static Close close(List<Buffer> buffers) {
        List<Long> ids = new ArrayList<>(buffers.size());
        for (Buffer b : buffers) {
            ids.add(b.id);
        }
        return new Close(ids, unsaved(buffers));
    }

    private static List<Long> unsaved(List<Buffer> buffers) {
        List<Long> out = new ArrayList<>();
        for (Buffer b : buffers) {
            if (b.dirty()) {
                out.add(b.id);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ told by a flow

    /** Where the caret is in the tab now in front. */
    void position(Fronted f) {
        Buffer b = ws.byId(f.id());
        if (b != null) {
            ui.position(b.position());
        }
    }

    /** The caret moved in the document in {@code field}; the status line shows it for the front one. */
    void caret(String field, int line, int column) {
        Buffer b = ws.byField(field);
        if (b != null) {
            b.caret(line, column);
            if (b == ws.front()) {
                ui.position(b.position());
            }
        }
    }

    /** {@code MarkText}'s colours, applied if the document still says what they were worked out for. */
    void marked(Marked m) {
        Buffer b = ws.byField(m.field());
        if (b != null) {
            b.marked(m);
        }
    }

    /** Unfold the tree down to a tab's file, or say why not. */
    void reveal(Path file, String name) {
        if (!nav.reveal(file)) {
            ui.status(name + " is not inside the folder shown", false);
        }
    }

    /** {@code ListFolder}'s answer, as a level of the tree. */
    void listed(Listed m) {
        nav.give(nav.children(m));
    }

    /** A level with nothing to list: the tree's empty top before a folder is shown. */
    void given(TreeView.Children level) {
        nav.give(level);
    }

    /** Enter on a folder opens it in place. */
    void activated(Object item) {
        if (item instanceof Path p && nav.isFolder(p)) {
            nav.expand(p);
        }
    }

    void revealed(Object item, boolean reached) {
        nav.revealed(item, reached);
    }

    void copy(Path path) {
        gui.clipboard().set(path.toString());
    }

    // ------------------------------------------------------------------ what a chord does to the view alone

    void cycle(int delta) {
        ws.cycle(delta);
    }

    void focusPath() {
        nav.focusPath();
    }

    void focusTree() {
        nav.focusTree();
    }

    /** In ({@code 1}), out ({@code -1}), or back to where it started ({@code 0}). */
    void zoom(int direction) {
        if (direction > 0) {
            gui.zoomIn();
        } else if (direction < 0) {
            gui.zoomOut();
        } else {
            gui.resetZoom();
        }
    }
}
