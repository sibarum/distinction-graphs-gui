package sibarum.algcad;

import dev.vexelray.framework.api.Draw;
import dev.vexelray.gui.core.Drawn;
import dev.vexelray.gui.core.Frame;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.TechniqueView;
import dev.vexelray.gui.core.edit.Change;
import dev.vexelray.gui.core.edit.History;
import dev.vexelray.gui.core.input.CursorShape;
import dev.vexelray.gui.core.input.DragEvent;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.keymap.Keymap;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.runtime.core.Timer;
import sibarum.algcad.Intent.Command;
import sibarum.algcad.LineMessages.Carried;
import sibarum.algcad.LineMessages.Dropped;
import sibarum.algcad.LineMessages.Focused;
import sibarum.algcad.LineMessages.Nudged;
import sibarum.algcad.LineMessages.Stepped;
import sibarum.algcad.PlayMessages.PlayTick;
import sibarum.algcad.StyleMessages.Chosen;
import sibarum.algcad.core.Board;
import sibarum.algcad.core.DraftMessages.Typed;
import sibarum.algcad.core.Style;
import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Program;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Signs;
import sibarum.algcad.core.lang.Track;
import sibarum.algcad.march.Glow;
import sibarum.algcad.march.GlowTechnique;
import sibarum.algcad.march.Shade;
import sibarum.algcad.march.Shaded;
import sibarum.atchung.Sender;
import sibarum.tactroller.api.Key;
import sibarum.tactroller.api.Modifier;

import java.time.Duration;
import java.util.List;

/** The view: what the drafter decided, shown, and where the person looks from, which is nobody else's business. */
@dev.vexelray.runtime.api.View
final class View {

    private static final long GLIDE = 350_000_000L;
    private static final double TURN = .008;
    private static final Duration TICK = Duration.ofMillis(100);
    /** How many radii away the eye is when what is drawn fits. */
    private static final double FITS = 2.8;

    /** Where the eye is, about what middle, and how large what it looks at is. */
    record Eye(double yaw, double pitch, double away, double x, double y, double z, double radius) {
        Eye turned(double yaw, double pitch, double away) {
            return new Eye(yaw, pitch, away, x, y, z, radius);
        }
    }

    /**
     * What is drawn in each frame: from one eye to another, beginning at {@code began}, by {@link System#nanoTime}; and the
     * particle where it is on its track then.
     */
    record Scene(TechniqueView view, List<Double> values, Eye from, Eye to, long began, Track track, Play play) {
        Scene seen(TechniqueView view, List<Double> values) {
            return new Scene(view, values, from, to, began, track, play);
        }

        Scene looked(Eye from, Eye to, long began) {
            return new Scene(view, values, from, to, began, track, play);
        }

        Scene played(Track track, Play play) {
            return new Scene(view, values, from, to, began, track, play);
        }
    }

    Scene scene = new Scene(null, List.of(), new Eye(-.9, .42, 4.5, 0, 0, 0, 1.4), new Eye(-.9, .42, 4.5, 0, 0, 0, 1.4), 0,
            Track.NONE, Play.NONE);

    private final Gui gui;
    private final Ui ui;
    private final Sender<Intent> intents;
    private Board.Undoable known = new Board.Undoable(-1, 0, 0, 0);
    private Board board;
    private long typed;
    private Typed last;
    private String dragging = "";
    private final Timer timer;
    /** The ticks while it plays, or null. */
    private Timer.Scheduled ticking;
    /** Whether the time is being dragged, so that its slider is where the pointer is. */
    private boolean seeking;
    /** The shape a shader was last asked for, and the one drawn. */
    private Shade asked;
    /** The style what is drawn now is in, which is the one chosen once its shader is there. */
    private Style drawnAs = Style.GLOW;
    /** What the numbers of that were then. */
    private List<Double> numbers = List.of();
    private TechniqueView before;
    private boolean seen;
    private int w;
    private int h;

    View(Gui gui, Keymap keys, Ui ui, Sender<Intent> intents, Sender<Focused> focused, Sender<Stepped> stepped,
         Sender<Nudged> nudged, Sender<Carried> carried, Sender<Dropped> dropped, Sender<Chosen> chosen, Timer timer) {
        this.gui = gui;
        this.timer = timer;
        this.ui = ui;
        this.intents = intents;
        ui.says(focused, stepped, nudged, carried, dropped);
        ui.tiles().says(chosen);
        gui.hear(ui.picture(), NodeEvent.RESIZE, layout -> {
            w = Math.round(layout.rect().w());
            h = Math.round(layout.rect().h());
            if (scene.view() != null) {
                scene.view().size(w, h);
            }
        });
        gui.hear(ui.picture(), NodeEvent.DRAG, this::orbit);
        gui.hear(ui.picture(), NodeEvent.WHEEL, e -> look(scene.to().yaw(), scene.to().pitch(),
                Math.clamp(scene.to().away() * Math.exp(e.dy() * .0026), scene.to().radius() * .6, scene.to().radius() * 14)));
        gui.cursor(ui.picture(), CursorShape.GRAB);
        command(keys, "file.new", "New drawing", Command.NEW, Shortcut.of(Key.N, Modifier.CONTROL));
        command(keys, "file.open", "Open a drawing", Command.OPEN, Shortcut.of(Key.O, Modifier.CONTROL));
        command(keys, "file.save", "Save the drawing", Command.SAVE, Shortcut.of(Key.S, Modifier.CONTROL));
        command(keys, "file.save-as", "Save the drawing in another file", Command.SAVE_AS, Shortcut.of(Key.S, Modifier.CONTROL, Modifier.SHIFT));
        ui.files(intents);
        command(keys, "line.remove", "Remove the line", Command.REMOVE, Shortcut.of(Key.D, Modifier.CONTROL));
        command(keys, "view.fit", "Fit what is drawn", Command.FIT, Shortcut.of(Key.F, Modifier.CONTROL));
        command(keys, "view.play", "Play or pause", Command.PLAY, Shortcut.of(Key.SPACE, Modifier.CONTROL));
        command(keys, "view.zoom-in", "Zoom in", Command.ZOOM_IN, Shortcut.of(Key.EQUAL, Modifier.CONTROL));
        command(keys, "view.zoom-out", "Zoom out", Command.ZOOM_OUT, Shortcut.of(Key.MINUS, Modifier.CONTROL));
        command(keys, "view.zoom-reset", "Reset zoom", Command.ZOOM_RESET, Shortcut.of(Key.DIGIT_0, Modifier.CONTROL));
    }

    private void command(Keymap keys, String id, String label, Command command, Shortcut... chords) {
        keys.action(id, label, chords).sends(intents, new Intent(command));
    }

    // ------------------------------------------------------------------ the picture

    /** Sets the eye and the program's numbers. No shader is made for either. */
    @Draw
    public static long draw(Scene s, Frame frame, Drawn out) {
        if (s.view() == null) {
            return Frame.NEVER;
        }
        double past = frame.reducedMotion() ? 1 : Math.clamp((frame.monoNanos() - s.began()) / (double) GLIDE, 0, 1);
        double t = 1 - (1 - past) * (1 - past) * (1 - past);
        Eye a = s.from();
        Eye b = s.to();
        out.param(s.view(), 0, (float) between(a.yaw(), b.yaw(), t));
        out.param(s.view(), 1, (float) between(a.pitch(), b.pitch(), t));
        out.param(s.view(), 2, (float) between(a.away(), b.away(), t));
        out.param(s.view(), 3, (float) between(a.x(), b.x(), t));
        out.param(s.view(), 4, (float) between(a.y(), b.y(), t));
        out.param(s.view(), 5, (float) between(a.z(), b.z(), t));
        out.param(s.view(), 6, (float) between(a.radius(), b.radius(), t));
        for (int i = 0; i < s.values().size(); i++) {
            out.param(s.view(), 7 + i, s.values().get(i).floatValue());
        }
        if (s.track().none()) {
            // Not followed yet: out of sight, and not in the middle. With more numbers than this there is no particle.
            for (int axis = 0; axis < 3 && s.values().size() <= Program.SLOTS - 3; axis++) {
                out.param(s.view(), Glow.POINT + axis, 1e6f);
            }
            return past < 1 ? frame.presentNanos() : Frame.NEVER;
        }
        double at = s.play().now(frame.monoNanos());
        for (int axis = 0; axis < 3; axis++) {
            out.param(s.view(), Glow.POINT + axis, s.track().at(at, axis));
        }
        return past < 1 || s.play().on() && at < s.play().seconds() ? frame.presentNanos() : Frame.NEVER;
    }

    private static double between(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private void orbit(DragEvent d) {
        if (d.phase() == DragEvent.Phase.MOVE) {
            look(scene.to().yaw() - d.dx() * TURN, Math.clamp(scene.to().pitch() + d.dy() * TURN, -1.5, 1.5), scene.to().away());
        }
    }

    private void look(double yaw, double pitch, double away) {
        Eye to = scene.to().turned(yaw, pitch, away);
        scene = scene.looked(to, to, 0);
    }

    private void glide(Eye to) {
        if (!to.equals(scene.to())) {
            scene = scene.looked(scene.to(), to, System.nanoTime());
        }
    }

    void fit() {
        Eye e = scene.to();
        glide(new Eye(e.yaw(), e.pitch(), e.radius() * FITS, e.x(), e.y(), e.z(), e.radius()));
    }

    /** What to make a shader of, or null when what is drawn needs no other. */
    Shade needs(Program p, boolean point) {
        Shade needed = p == null ? null : new Shade(p.shape(), point, ui.tiles().chosen());
        if (p == null || needed.equals(asked)) {
            return null;
        }
        asked = needed;
        numbers = p.values();
        return needed;
    }

    /** Shows it as {@code style} from now on. What to make a shader of for that, or null when nothing is drawn or it is so already. */
    Shade styled(Style style) {
        ui.tiles().show(style);
        if (asked == null || asked.style() == style) {
            return null;
        }
        asked = new Shade(asked.shape(), asked.point(), style);
        return asked;
    }

    /** Whether what is drawn now has a particle in it. */
    boolean drawnWithPoint() {
        return scene.view() != null && asked != null && asked.point();
    }

    Style drawnAs() {
        return drawnAs;
    }

    /** What the board's own program is drawn with. */
    private Shade shade(Program p) {
        return new Shade(p.shape(), board.reading().motion().isPresent(), ui.tiles().chosen());
    }

    // ------------------------------------------------------------------ playing

    private void play(Play next) {
        scene = scene.played(scene.track(), next);
        if (next.on() && ticking == null) {
            ticking = timer.every(TICK, PlayTick.TOPIC, new PlayTick());
        } else if (!next.on() && ticking != null) {
            ticking.cancel();
            ticking = null;
        }
        said();
    }

    private void said() {
        Play p = scene.play();
        double at = p.now(System.nanoTime());
        ui.plays(!scene.track().none(), p.on(), seeking || p.seconds() == 0 ? -1 : (float) (at / p.seconds()), at, p.seconds());
    }

    void tick() {
        if (scene.play().on() && scene.play().ended(System.nanoTime())) {
            play(scene.play().turned(System.nanoTime()));
        } else {
            said();
        }
    }

    void seek(double part) {
        seeking = true;
        play(scene.play().from(part * scene.play().seconds(), System.nanoTime()));
    }

    void sought() {
        seeking = false;
        said();
    }

    /** A shader is ready. The last picture stays until it is, and one that something newer has overtaken is dropped. */
    void put(Shaded s) {
        if (!s.of().equals(asked)) {
            return;
        }
        Program p = board.reading().program().orElse(null);
        if (p == null) {
            asked = null;   // measured before the drawing was put away
            return;
        }
        TechniqueView.Params params = new TechniqueView.Params();
        TechniqueView view = TechniqueView.of(params, new GlowTechnique(params, s)).size(w, h);
        ui.picture().image(view);
        if (before != null) {
            before.close();
        }
        before = scene.view();   // may still be on its way out
        scene = scene.seen(view, shade(p).equals(asked) ? p.values() : numbers);
        drawnAs = asked.style();
        ui.picture().name("drawn as " + drawnAs.label).opacity(1);   // what a script waits for, and a screen reader says
    }

    // ------------------------------------------------------------------ the lines

    void show(Board b) {
        board = b;
        remember(b.undo());
        ui.show(b, b.heard() < typed, dragging);
        if (!b.track().equals(scene.track())) {
            // Another path is played on from the same moment, so that a number turned shows at once what it does.
            Play on = scene.track().none() ? Play.NONE : scene.play();
            scene = scene.played(b.track(), on);
            play(on.of(b.track().seconds(), System.nanoTime()));
        }
        Program p = b.reading().program().orElse(null);
        if (p == null) {
            if (scene.view() != null && b.reading() != Reading.NOTHING) {
                ui.picture().image((TechniqueView) null);
                before = scene.view();
                scene = scene.seen(null, List.of());
                asked = null;
            }
            return;
        }
        if (shade(p).equals(asked)) {
            scene = scene.seen(scene.view(), p.values());
        }
        Extent e = b.extent().equals(Extent.NOTHING) ? b.track().extent() : b.extent();
        if (e.equals(Extent.NOTHING)) {
            return;   // not measured yet, or there is nothing to look at
        }
        Eye now = scene.to();
        double away = seen ? now.away() : e.radius() * FITS;
        seen = true;
        glide(new Eye(now.yaw(), now.pitch(), away, e.x(), e.y(), e.z(), e.radius()));
    }

    /** What a field says, with what was just typed made a sign; null when that is known already. */
    Typed typed(TextField.Changed c) {
        int line = Integer.parseInt(c.field().substring(c.field().lastIndexOf('.') + 1));
        TextField field = ui.field(line);
        if (field == null || ui.given(line, c.text())) {
            // Not the person's, but hearing it cut the run before it short: what that one carried is said again.
            return last != null && board.heard() < last.count() ? last : null;
        }
        Signs.Typed sign = Signs.typed(c.text(), Math.min(field.caret(), c.text().length()));
        if (!sign.text().equals(c.text())) {
            field.text(sign.text()).caret(sign.caret());
        }
        field.history().clear();
        ui.typed(line, sign.text());
        last = new Typed(line, sign.text(), ++typed);
        return last;
    }

    void dragging(String slider) {
        dragging = slider;
    }

    /** A change to the drawing, in the window's history among everything else the person did. */
    private record Past(Sender<Intent> intents, Command command) implements Change {
        @Override
        public Change apply() {
            intents.send(new Intent(command));
            return new Past(intents, command == Command.UNDO ? Command.REDO : Command.UNDO);
        }
    }

    private void remember(Board.Undoable now) {
        History history = gui.history();
        boolean another = now.era() != known.era();
        if (another) {
            history.forget(c -> c instanceof Past);
        }
        for (long i = another ? now.made() - now.past() : known.made(); i < now.made(); i++) {
            history.record(new Past(intents, Command.UNDO));
        }
        known = now;
    }

    void asked(Command c) {
        switch (c) {
            case UNDO -> gui.undo(gui.history());
            case REDO -> gui.redo(gui.history());
            case FIT -> fit();
            case PLAY -> {
                if (!scene.track().none()) {
                    play(scene.play().turned(System.nanoTime()));
                }
            }
            case START -> play(scene.play().from(0, System.nanoTime()));
            case ZOOM_IN -> gui.zoomIn();
            case ZOOM_OUT -> gui.zoomOut();
            case ZOOM_RESET -> gui.resetZoom();
            default -> {
            }
        }
    }
}
