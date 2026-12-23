package sibarum.distinctions;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.edit.Change;
import dev.vexelray.gui.core.edit.History;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.keymap.Keymap;
import sibarum.atchung.Sender;
import sibarum.distinctions.CanvasMessages.Dragged;
import sibarum.distinctions.CanvasMessages.Dropped;
import sibarum.distinctions.CanvasMessages.Hovered;
import sibarum.distinctions.CanvasMessages.Tapped;
import sibarum.distinctions.Intent.Command;
import sibarum.distinctions.core.Board;
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.BoardMessages.Moved;
import sibarum.kronometer.anim.Motion;
import sibarum.tactroller.api.Key;
import sibarum.tactroller.api.Modifier;

import java.util.Map;

/**
 * The view: what the explorer decided, shown. A {@code @View}, so it runs on the GUI thread, in each frame.
 *
 * <p>It decides nothing, handles no gesture and subscribes to nothing. What the person does is a flow
 * ({@link ExplorerFlows}), and so is a new {@link Board} arriving; the methods here are what those flows' steps call.
 */
@dev.vexelray.runtime.api.View
final class View {

    private final Gui gui;
    private final Ui ui;
    private final Sender<Intent> intents;
    /** The past the window's history was last brought in step with. */
    private Board.Undoable known = new Board.Undoable(-1, 0, 0, 0);
    /** The board shown, null before the first. */
    private Board board;

    View(Gui gui, Keymap keys, Ui ui, Sender<Intent> intents, Sender<Tapped> tapped, Sender<Dragged> dragged,
         Sender<Dropped> dropped, Sender<Hovered> hovered, Sender<Fold> folds) {
        this.gui = gui;
        this.ui = ui;
        this.intents = intents;
        ui.canvas().says(tapped, dragged, dropped, hovered);
        ui.says(folds);
        // Every chord as a declaration: a stable id, what the person calls it, and what it sends. The person may
        // rebind them from the title bar's key button, so a chord is written nowhere else.
        command(keys, intents, "pick.nothing", "Pick nothing", Command.PICK_NOTHING, Shortcut.of(Key.ESCAPE));
        command(keys, intents, "pick.exchange", "Exchange sides", Command.EXCHANGE, Shortcut.of(Key.E, Modifier.CONTROL));
        command(keys, intents, "graph.new", "New graph", Command.NEW_GRAPH, Shortcut.of(Key.N, Modifier.CONTROL));
        command(keys, intents, "graph.add", "Add a place", Command.ADD_PLACE, Shortcut.of(Key.P, Modifier.CONTROL));
        command(keys, intents, "pick.open-plus", "Open by +", Command.OPEN_PLUS, Shortcut.of(Key.O, Modifier.CONTROL));
        command(keys, intents, "pick.open-times", "Open by ×", Command.OPEN_TIMES,
                Shortcut.of(Key.O, Modifier.CONTROL, Modifier.SHIFT));
        command(keys, intents, "pick.close", "Close with another", Command.CLOSE_WITH, Shortcut.of(Key.K, Modifier.CONTROL));
        command(keys, intents, "pick.join", "Join with another", Command.JOIN_WITH, Shortcut.of(Key.J, Modifier.CONTROL));
        command(keys, intents, "pick.remove", "Remove", Command.REMOVE, Shortcut.of(Key.D, Modifier.CONTROL));
        command(keys, intents, "graph.clear-loose", "Clear loose ends", Command.CLEAR_LOOSE, Shortcut.of(Key.L, Modifier.CONTROL));
        command(keys, intents, "view.fold-left", "Fold the graphs", Command.FOLD_LEFT, Shortcut.of(Key.DIGIT_1, Modifier.CONTROL));
        command(keys, intents, "view.fold-right", "Fold the details", Command.FOLD_RIGHT, Shortcut.of(Key.DIGIT_2, Modifier.CONTROL));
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

    /** Put {@code board}'s words up now, and give the motion that takes the canvas to it. */
    Motion show(Board board) {
        this.board = board;
        remember(board.undo());
        ui.show(board);
        return ui.canvas().show(board);
    }

    /**
     * A change to the graph, in the window's history. It holds nothing of the graph: the explorer has every past, and this
     * is its place in the order of what the person did, among what they typed.
     */
    private record Step(Sender<Intent> intents, Command command) implements Change {

        @Override
        public Change apply() {
            intents.send(new Intent(command));
            return new Step(intents, command == Command.UNDO ? Command.REDO : Command.UNDO);
        }
    }

    /**
     * Bring the window's history in step with the explorer's: Ctrl+Z is the window's, and a field that has the keyboard
     * takes it before any chord of the application's could. Only the newest board is seen, so there may be several.
     */
    private void remember(Board.Undoable now) {
        History history = gui.history();
        boolean another = now.era() != known.era();
        if (another) {
            history.forget(c -> c instanceof Step);
        }
        for (long i = another ? now.made() - now.past() : known.made(); i < now.made(); i++) {
            history.record(new Step(intents, Command.UNDO));
        }
        known = now;
    }

    void back(boolean undo) {
        if (undo) {
            gui.undo(gui.history());
        } else {
            gui.redo(gui.history());
        }
    }

    /** The keyboard to the value field, which is opened for it. */
    void toValue() {
        if (!ui.folds().rightOpen()) {
            intents.send(new Intent(Command.FOLD_RIGHT));
        }
        gui.focus(ui.value().node());
    }

    Motion fold(Fold f) {
        return ui.fold(f);
    }

    Board board() {
        return board;
    }

    /** Glimpse {@code values}, worked out from {@code of}; nothing when another board has come since. */
    Motion glimpse(Board of, Map<Integer, String> values) {
        return ui.canvas().glimpse(of == board ? values : Map.of());
    }

    void drag(int place, At at) {
        ui.canvas().drag(place, at);
    }

    Moved drop(int place, At at) {
        return new Moved(place, at);
    }

    /** In ({@code 1}), out ({@code -1}), back to where it started ({@code 0}), or none of these ({@code null}). */
    void zoom(Integer direction) {
        if (direction == null) {
            return;
        }
        if (direction > 0) {
            gui.zoomIn();
        } else if (direction < 0) {
            gui.zoomOut();
        } else {
            gui.resetZoom();
        }
    }
}
