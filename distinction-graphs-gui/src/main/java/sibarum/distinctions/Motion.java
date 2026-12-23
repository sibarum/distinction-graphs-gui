package sibarum.distinctions;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Timing;
import dev.vexelray.gui.widget.Cues;

/**
 * The application's one tempo, on the framework's clock.
 *
 * <h2>What the window does already, and what is handed over here</h2>
 *
 * <p>Every window the framework builds already fades its colours, slides a node that layout moved, and fades a node
 * up as it is added and down before it is removed (the framework's {@code WindowMotion}). Nothing here has to ask for
 * that. What it asks of this code is to keep the nodes and change them: a list rebuilt from new nodes is every row
 * leaving and every row arriving, so use {@code Node.keyed} for anything drawn from a list.
 *
 * <p>A widget's own motion is different: it animates only when it is handed a {@link Timing} ({@link Cues} here),
 * and without one it cuts. A timing is a tempo, stated as data; the window's
 * clock runs it, so the tempi are said here, in one place.
 *
 * <p>A cue has to be <em>noticed</em>, and once its attack and release are taken out a short one has too little visible
 * motion left. The canvas's glide is its own ({@link Canvas}).
 *
 * <p>{@code settle} on the automation socket waits these out, so a script's photograph is of the window at rest.
 */
final class Motion {

    /** What being seen costs, in milliseconds. */
    static final long CUE = 240;

    /** What pointing something out costs: longer, as it is small and may be anywhere on the canvas. */
    static final Timing POINT = Timing.millis(700, Timing.Curve.LINEAR);

    /** One-shot pictures over a node: this did not work. */
    final Cues cues;

    Motion(Gui gui) {
        this.cues = new Cues(gui, Timing.millis(CUE, Timing.Curve.LINEAR));
    }
}
