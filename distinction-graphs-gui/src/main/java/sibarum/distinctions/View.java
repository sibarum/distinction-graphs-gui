package sibarum.distinctions;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.keymap.Keymap;
import sibarum.atchung.Sender;
import sibarum.distinctions.CanvasMessages.Dragged;
import sibarum.distinctions.CanvasMessages.Dropped;
import sibarum.distinctions.CanvasMessages.Tapped;
import sibarum.distinctions.Intent.Command;
import sibarum.distinctions.core.Board;
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.BoardMessages.Moved;
import sibarum.kronometer.anim.Motion;
import sibarum.tactroller.api.Key;
import sibarum.tactroller.api.Modifier;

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

    View(Gui gui, Keymap keys, Ui ui, Sender<Intent> intents, Sender<Tapped> tapped, Sender<Dragged> dragged,
         Sender<Dropped> dropped) {
        this.gui = gui;
        this.ui = ui;
        ui.canvas().says(tapped, dragged, dropped);
        // Every chord as a declaration: a stable id, what the person calls it, and what it sends. The person may
        // rebind them from the title bar's key button, so a chord is written nowhere else.
        command(keys, intents, "pick.nothing", "Pick nothing", Command.PICK_NOTHING, Shortcut.of(Key.ESCAPE));
        command(keys, intents, "pick.exchange", "Exchange sides", Command.EXCHANGE, Shortcut.of(Key.E, Modifier.CONTROL));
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
        ui.show(board);
        return ui.canvas().show(board);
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
