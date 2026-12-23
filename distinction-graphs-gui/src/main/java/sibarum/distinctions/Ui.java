package sibarum.distinctions;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Keyed;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.LayoutEnums.Direction;
import dev.vexelray.gui.core.layout.LayoutEnums.Justify;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.core.text.Ellipsis;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Cue;
import dev.vexelray.gui.widget.StatusBar;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.gui.widget.TitleBar;
import sibarum.distinctions.Intent.Command;
import sibarum.distinctions.core.Board;
import sibarum.distinctions.core.Board.Standing;
import sibarum.distinctions.core.Examples;
import sibarum.distinctions.core.Explain;
import sibarum.atchung.Sender;
import sibarum.distinctions.core.Folds;
import sibarum.distinctions.core.Picked;
import sibarum.kronometer.Dur;
import sibarum.kronometer.Time;
import sibarum.kronometer.anim.Ease;
import sibarum.kronometer.anim.Tween;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The window: the examples and a key on the left, the graph in the middle, what is picked on the right, and a status
 * line under all of it. It decides nothing: every word here is the last {@link Board}'s.
 */
final class Ui {

    private static final float FIRST_W = 30;
    private static final float RULER = 10;
    private static final Dur REST = Dur.ms(100);

    private final Gui gui;
    private final Motion motion;
    private final TitleBar titleBar;
    private final StatusBar status;
    private final Canvas canvas;
    /** Every graph's button, by its key; the person's own come and go. */
    private final Map<String, Button> graphs = new LinkedHashMap<>();
    private final Keyed<Board.Own> own;
    private final Node none;
    private final Node name;
    private final Node about;
    private final Node picked;
    private final Node standing;
    private final TextField value;
    private final TextField called;
    private final Map<Command, Button> commands = new EnumMap<>(Command.class);
    private final Button undo;
    private final Button redo;
    private final Node steps;
    private final Node first;
    private final Side left;
    private final Side right;
    private Folds folds = Folds.OPEN;
    /** Which of the folds given is the last. */
    private long folding;
    /** A rem and the width between the window's edges, px, as last laid out, and whether both panels fit it. */
    private float rem;
    private float bodyW;
    private boolean fits = true;
    private Sender<Fold> folded;
    /** What was picked, and what the field was last given to show, so that what the person is typing is left alone. */
    private Picked was = Picked.NOTHING;
    private String shown = "";
    private String named = "";
    private String key = "";

    Ui(Gui gui, Motion motion, TitleBar titleBar) {
        this.gui = gui;
        this.motion = motion;
        this.titleBar = titleBar;
        canvas = new Canvas(gui);
        // Below the one place a graph begins with, which is in the middle.
        first = gui.column().floatAt(new Length.Less(Length.percent(50), Length.rem(FIRST_W / 2)), Length.percent(60))
                .width(Length.rem(FIRST_W)).gap(Length.rem(.8f)).alignItems(AlignItems.CENTER).visible(false).children(
                        note("One place, and nothing said of it yet. Begin with any of these."),
                        row(first(Landmarks.FIRST_VALUE, "Give it a value"), first(Landmarks.FIRST + "open-plus", "Open by +"),
                                first(Landmarks.FIRST + "open-times", "Open by ×")));
        canvas.under(first);

        status = new StatusBar(gui)
                .slot(Landmarks.STATUS_SUMMARY, StatusBar.Side.LEFT, "")
                .slot(Landmarks.STATUS_MESSAGE, StatusBar.Side.RIGHT, "");
        gui.landmark(Landmarks.STATUS, status.node());
        gui.landmark(Landmarks.STATUS_SUMMARY, status.slot(Landmarks.STATUS_SUMMARY));
        gui.landmark(Landmarks.STATUS_MESSAGE, status.slot(Landmarks.STATUS_MESSAGE));

        // ---------------------------------------------------------------- the left: what to look at, and a key
        Node list = gui.column().width(Length.FILL).alignItems(AlignItems.STRETCH);
        for (Examples.Example e : Examples.ALL) {
            list.append(graph(e.key(), e.name()));
        }
        Node key = gui.column().width(Length.FILL).gap(Length.rem(.3f)).alignItems(AlignItems.STRETCH);
        Node pairs = gui.row().width(Length.FILL);   // two columns, for the room the examples want
        Node[] columns = {gui.column().width(Length.grow(1.045f)).gap(Length.rem(.3f)),
                gui.column().width(Length.grow(1)).gap(Length.rem(.3f))};
        for (Standing s : Standing.values()) {
            columns[s.ordinal() % 2].append(gui.row().gap(Length.rem(.35f)).alignItems(AlignItems.CENTER).children(
                    gui.row().size(Length.rem(1), Length.rem(.85f)).corner(Length.rem(.2f))
                            .justify(Justify.CENTER).alignItems(AlignItems.CENTER).scroll(false, false)
                            .background(Canvas.fill(s))
                            .border(Length.dp(1.5f), Canvas.tone(s))
                            .children(gui.box().size(Length.rem(.4f), Length.rem(.14f)).background(Canvas.ink(s))),
                    note(s.word())));
        }
        key.append(pairs.children(columns));
        key.append(note("An arrow is the way a value went; a plain wire only had to agree. ⇄ may be exchanged.")
                .width(Length.FILL).wordWrap(true));
        Node yours = gui.column().width(Length.FILL).gap(Length.rem(.2f)).alignItems(AlignItems.STRETCH);
        own = yours.keyed(Board.Own::key, o -> graph(o.key(), o.name()));
        none = note("None yet. Start one, or change an example.").width(Length.FILL).wordWrap(true);
        left = new Side(gui, Landmarks.FOLD_LEFT, "Graphs and key", 14.5f, false, heading("Yours"), none, yours,
                command(Command.NEW_GRAPH, "New graph", Button.Kind.SECONDARY), heading("Examples"), list, heading("Key"), key);

        // ---------------------------------------------------------------- the middle: the graph
        name = gui.text("").textSize(Type.TITLE).fontWeight(600).textColor(Role.INK).width(Length.grow(1)).wordWrap(false)
                .ellipsis(Ellipsis.END);
        gui.landmark(Landmarks.NAME, name);
        about = gui.text("").textSize(Type.BODY).textColor(Role.DIM).width(Length.FILL).wordWrap(true);
        gui.landmark(Landmarks.ABOUT, about);
        undo = new Button(gui, "Undo").kind(Button.Kind.GHOST).name(Landmarks.UNDO).enabled(false);
        gui.landmark(Landmarks.UNDO, undo.node());
        redo = new Button(gui, "Redo").kind(Button.Kind.GHOST).name(Landmarks.REDO).enabled(false);
        gui.landmark(Landmarks.REDO, redo.node());
        Button tidy = new Button(gui, "Tidy").kind(Button.Kind.SECONDARY).name(Landmarks.TIDY);
        gui.landmark(Landmarks.TIDY, tidy.node());
        Node header = gui.column().width(Length.FILL).padding(Length.rem(1), Length.rem(1.4f)).gap(Length.rem(.4f))
                .alignItems(AlignItems.STRETCH)
                .children(gui.row().gap(Length.rem(1)).alignItems(AlignItems.CENTER).scroll(false, false).children(name,
                                command(Command.ADD_PLACE, "Add a place", Button.Kind.SECONDARY), undo.node(), redo.node(),
                                tidy.node()), about);
        Node middle = gui.column().width(Length.grow(1)).height(Length.FILL).alignItems(AlignItems.STRETCH)
                .scroll(false, false).children(header, canvas.node());

        // ---------------------------------------------------------------- the right: what is picked
        picked = gui.text("Nothing picked").textSize(Type.TITLE).fontWeight(600).textColor(Role.INK).width(Length.FILL)
                .wordWrap(true);
        gui.landmark(Landmarks.PICKED, picked);
        standing = gui.text("").textSize(Type.BODY).textColor(Role.DIM).width(Length.FILL).wordWrap(true);
        gui.landmark(Landmarks.STANDING, standing);
        value = new TextField(gui, "").name(Landmarks.VALUE).readOnly(true);
        value.node().width(Length.FILL).textSize(Type.VALUE);
        gui.landmark(Landmarks.VALUE, value.node());
        called = new TextField(gui, "").name(Landmarks.CALLED);
        called.node().width(Length.FILL).textSize(Type.BODY);
        gui.landmark(Landmarks.CALLED, called.node());
        steps = gui.text("").textSize(Type.BODY).textColor(Role.INK).width(Length.FILL).wordWrap(true);
        gui.landmark(Landmarks.STEPS, steps);
        right = new Side(gui, Landmarks.FOLD_RIGHT, "What is picked", 19, true, picked, standing, heading("Give it a value"), value.node(),
                row(command(Command.LET_GO, "Let go", Button.Kind.SECONDARY),
                        command(Command.EXCHANGE, "Exchange sides", Button.Kind.SECONDARY)),
                heading("Change the graph"),
                row(command(Command.OPEN_PLUS, "Open by +", Button.Kind.SECONDARY),
                        command(Command.OPEN_TIMES, "Open by ×", Button.Kind.SECONDARY)),
                row(command(Command.CLOSE_WITH, "Close with…", Button.Kind.SECONDARY),
                        command(Command.JOIN_WITH, "Join with…", Button.Kind.SECONDARY)),
                row(command(Command.PART, "Part", Button.Kind.SECONDARY),
                        command(Command.REMOVE, "Remove", Button.Kind.SECONDARY)),
                row(command(Command.CLEAR_LOOSE, "Clear loose ends", Button.Kind.SECONDARY)),
                heading("Call it"), called.node(), heading("How it is reached"), steps);

        // As wide as so many rem, which zoom changes when the window's own size does not.
        Node ruler = gui.box().floatAt(Length.ZERO, Length.ZERO).size(Length.rem(RULER), Length.rem(1)).hitInert(true);
        Node body = gui.row().width(Length.FILL).height(Length.grow(1)).alignItems(AlignItems.STRETCH).scroll(false, false)
                .childMotion(false)   // the panels' own motion moves what is between them
                .children(ruler, left.node, middle, right.node);
        gui.hear(ruler, NodeEvent.RESIZE, layout -> {
            rem = layout.rect().w() / RULER;
            fit();
        });
        gui.hear(body, NodeEvent.RESIZE, layout -> {
            bodyW = layout.rect().w();
            fit();
        });
        gui.root().direction(Direction.COLUMN).background(Role.PAGE).children(titleBar.node(), body, status.node());
    }

    /** Where to say that the window has room for both panels, or not. */
    void says(Sender<Fold> folded) {
        this.folded = folded;
    }

    /** Say so when whether both panels fit has changed. */
    private void fit() {
        if (rem <= 0 || bodyW <= 0) {
            return;
        }
        boolean both = bodyW >= DistinctionGraphs.BOTH_W_EM * rem;
        if (both != fits) {
            fits = both;
            folded.send(both ? Fold.ROOM : Fold.NO_ROOM);
        }
    }

    /** How open the left and the right are, 0 to 1. */
    float[] openness() {
        return new float[] {left.openness(), right.openness()};
    }

    Folds folds() {
        return folds;
    }

    /** Take {@code f} into account, and give the motion that takes the panels to where they are then. */
    sibarum.kronometer.anim.Motion fold(Fold f) {
        folds = switch (f) {
            case LEFT -> folds.turnLeft();
            case RIGHT -> folds.turnRight();
            case ROOM -> folds.withRoom(true);
            case NO_ROOM -> folds.withRoom(false);
        };
        long mine = ++folding;
        boolean moves = left.set(folds.leftOpen()) | right.set(folds.rightOpen());
        return () -> {
            if (moves) {
                Tween.run(Canvas.GLIDE, Canvas.FRAME, Ease.OUT_CUBIC, t -> {
                    if (mine == folding) {
                        left.at(t);
                        right.at(t);
                    }
                });
                Time.advance(REST);   // drawn at nothing before it is taken away, so that it is not cut off
                if (mine == folding) {
                    left.rest();
                    right.rest();
                }
            }
        };
    }

    private Node row(Node... children) {
        return gui.row().gap(Length.rem(.6f)).children(children);
    }

    /** The button for a command that is also a chord. */
    private Node command(Command c, String label, Button.Kind kind) {
        Button b = new Button(gui, label).kind(kind).name(c.landmark());
        gui.landmark(c.landmark(), b.node());
        commands.put(c, b);
        return b.node();
    }

    /** A button of what a graph just begun offers. */
    private Node first(String landmark, String label) {
        Button b = new Button(gui, label).kind(Button.Kind.SECONDARY).name(landmark);
        gui.landmark(landmark, b.node());
        return b.node();
    }

    /** The button that opens a graph. */
    private Node graph(String key, String name) {
        Button b = new Button(gui, name).kind(Button.Kind.GHOST).name(Landmarks.EXAMPLE + key);
        gui.landmark(Landmarks.EXAMPLE + key, b.node());
        graphs.put(key, b);
        return b.node();
    }

    private Node heading(String text) {
        return gui.text(text).textSize(Type.SMALL).fontWeight(600).textColor(Role.DIM);
    }

    private Node note(String text) {
        return gui.text(text).textSize(Type.SMALL).textColor(Role.DIM);
    }

    Canvas canvas() {
        return canvas;
    }

    TextField value() {
        return value;
    }

    /** Every word of {@code b} that is not on the canvas. */
    void show(Board b) {
        titleBar.title(b.name() + " — " + DistinctionGraphs.TITLE);
        this.name.text(b.name());
        about.text(b.about());
        own.reconcile(b.own(), (o, node) -> graphs.get(o.key()).label(o.name()));
        none.visible(b.own().isEmpty());
        graphs.keySet().removeIf(k -> k.startsWith("mine-") && b.own().stream().noneMatch(o -> o.key().equals(k)));
        graphs.forEach((k, button) -> button.kind(k.equals(b.key()) ? Button.Kind.PRIMARY : Button.Kind.GHOST));

        String title = Explain.title(b);
        picked.text(title.isEmpty() ? "Nothing picked" : title);
        standing.text(Explain.standing(b));
        steps.text(String.join("\n", Explain.steps(b)));
        boolean place = b.picked().isPlace();
        String given = place ? b.graph().place(b.picked().id()).given().map(Object::toString).orElse("") : "";
        boolean moved = !b.picked().equals(was) || !b.key().equals(key);
        value.readOnly(!place);
        if (moved || !given.equals(shown)) {
            value.text(given);
        }
        if (moved && place && folds.rightOpen()) {
            // Pick and type: a value is what a place is most often picked to be given.
            gui.focus(value.node());
            value.select(0, given.length());
        }
        was = b.picked();
        shown = given;
        key = b.key();
        // The name field is the picked place's, and the graph's when no place is picked.
        String name = place ? b.graph().place(b.picked().id()).label() : b.picked().isDistinction() ? "" : b.name();
        called.readOnly(b.picked().isDistinction());
        if (moved || !name.equals(named)) {
            called.text(name);
        }
        named = name;
        commands.get(Command.LET_GO).enabled(!given.isEmpty());
        commands.get(Command.EXCHANGE).enabled(b.exchangeable().isPresent());
        for (Command c : new Command[] {Command.OPEN_PLUS, Command.OPEN_TIMES, Command.CLOSE_WITH, Command.JOIN_WITH}) {
            commands.get(c).enabled(place);
        }
        commands.get(Command.PART).enabled(b.parts());
        boolean something = place || b.picked().isDistinction();
        commands.get(Command.REMOVE).label(something ? "Remove" : "Remove graph").enabled(something || b.sheet().mine());
        commands.get(Command.CLEAR_LOOSE).enabled(b.loose());
        first.visible(b.beginning());
        undo.enabled(b.undo().past() > 0);
        redo.enabled(b.undo().next() > 0);

        status.text(Landmarks.STATUS_SUMMARY, b.summary());
        status.text(Landmarks.STATUS_MESSAGE, b.message());
        if (b.alert()) {
            motion.cues.play(status.node(), Cue.ring(Role.DANGER, 2));
            Node because = b.pointed().isPresent() ? canvas.joint(b.pointed().getAsInt()) : null;
            if (because != null) {
                motion.cues.play(because, Cue.wash(Role.ACCENT).with(Cue.ring(Role.INK, 2)), Motion.POINT);
            }
        }
    }
}
