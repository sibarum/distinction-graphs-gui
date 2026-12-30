package sibarum.algcad;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.IconSource;
import dev.vexelray.gui.core.Keyed;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.Timing;
import dev.vexelray.gui.core.edit.History;
import dev.vexelray.gui.core.input.ClaimScope;
import dev.vexelray.gui.core.input.CursorShape;
import dev.vexelray.gui.core.input.DragEvent;
import dev.vexelray.gui.core.input.FocusCause;
import dev.vexelray.gui.core.input.InteractionState;
import dev.vexelray.gui.core.input.Menu;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.LayoutEnums.Direction;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.layout.NodeLayout;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.core.style.Shape;
import dev.vexelray.gui.core.text.Ellipsis;
import dev.vexelray.gui.core.text.Span;
import dev.vexelray.gui.icons.Icon;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.IconButton;
import dev.vexelray.gui.widget.Slider;
import dev.vexelray.gui.widget.StatusBar;
import dev.vexelray.gui.widget.Tabs;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.gui.widget.TitleBar;
import dev.vexelray.runtime.home.Settings;
import sibarum.algcad.LineMessages.Carried;
import sibarum.algcad.LineMessages.Dropped;
import sibarum.algcad.LineMessages.Focused;
import sibarum.algcad.LineMessages.Nudged;
import sibarum.algcad.LineMessages.Stepped;
import sibarum.algcad.core.Board;
import sibarum.algcad.core.Making;
import sibarum.algcad.core.Styles;
import sibarum.algcad.core.MoveMessages.Place;
import sibarum.algcad.core.Widths;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Reading;
import sibarum.atchung.Sender;
import sibarum.tactroller.api.Key;
import sibarum.tactroller.api.Modifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The window: the lines on the left, the picture in the middle, what writes lines on the right. It decides nothing. */
final class Ui {

    private static final Length MATH = Length.rem(.9f);
    private static final Length SMALL = Length.rem(.875f);
    private static final Timing TURNED = Timing.millis(180, Timing.Curve.OUT_CUBIC);
    private static final Pattern WORD = Pattern.compile("(?<particle>\\p{L}[\\p{L}\\p{N}_&&[^²³]]*\\.\\p{L}+['′″]*)|(?<name>\\p{L}[\\p{L}\\p{N}_&&[^²³]]*)|(?<number>\\d+(?:[./]\\d+)?)");
    private static final Pattern DEFINES = Pattern.compile("\\s*(\\p{L}[\\p{L}\\p{N}_]*)\\s*[:=(].*");

    /** A line's nodes, and what its field was last given or last said. */
    private final class Row {
        final TextField field;
        final Node note;
        final Node number;
        final Keyed<Slide> slides;
        final Map<Integer, Slider> sliders = new HashMap<>();
        final Map<Integer, Node> words = new HashMap<>();
        String text;

        Row(TextField field, Node number, Node note, Node under) {
            this.field = field;
            this.number = number;
            this.note = note;
            this.slides = under.keyed(Slide::which, s -> slide(this, s));
        }
    }

    private record Slide(int line, int which, String text, float part) {
    }

    /**
     * A line being dragged by its number.
     *
     * @param others the lines it goes among, in their order, which nothing but this changes meanwhile
     * @param from   how many of those were above it
     * @param y      where the pointer took hold of it
     * @param at     how many are above it now
     */
    private record Carry(int line, List<Integer> others, int from, float y, int at) {
    }

    private final Gui gui;
    private final TitleBar titleBar;
    private final StatusBar status;
    private final Keyed<Line> lines;
    private final Map<Integer, Row> rows = new HashMap<>();
    /** Those and the ones still fading out: a line undone back in that time gets its old node, and so its old row. */
    private final Map<Node, Row> built = new HashMap<>();
    private final Map<Making, IconButton> makes = new HashMap<>();
    private final Node name;
    private final Button bringBack;
    private final IconButton undo;
    private final IconButton redo;
    private final Tiles tiles;
    private final Tabs pages;
    private final Node picture;
    private final Node player;
    private final IconButton play;
    private final Slider time;
    private final Node timeSaid;
    private String said = "";
    private boolean playable;
    private Sender<Focused> focused;
    private Sender<Stepped> stepped;
    private Sender<Nudged> nudged;
    private Sender<Carried> carried;
    private Sender<Dropped> dropped;
    /** The lines as last shown, in their order. */
    private List<Integer> order = List.of();
    /** The line being dragged, or null. */
    private Carry carry;
    /** The line the drafter last said the person is on. */
    private int current = -1;
    /** The lines the person has gone to since, which it has yet to say. */
    private final List<Integer> went = new ArrayList<>();

    Ui(Gui gui, TitleBar titleBar, Settings settings) {
        this.gui = gui;
        this.titleBar = titleBar;
        status = new StatusBar(gui).slot(Landmarks.STATUS_DRAWN, StatusBar.Side.LEFT, "")
                .slot(Landmarks.STATUS_MESSAGE, StatusBar.Side.RIGHT, "");
        gui.landmark(Landmarks.STATUS, status.node());
        gui.landmark(Landmarks.STATUS_DRAWN, status.slot(Landmarks.STATUS_DRAWN));
        gui.landmark(Landmarks.STATUS_MESSAGE, status.slot(Landmarks.STATUS_MESSAGE));

        name = gui.text("").fontWeight(600).textColor(Role.INK).width(Length.grow(1)).wordWrap(false).ellipsis(Ellipsis.END);
        gui.landmark(Landmarks.NAME, name);
        Node header = gui.row().width(Length.FILL).gap(Length.rem(.5f)).padding(Length.ZERO, Length.rem(.4f)).alignItems(AlignItems.CENTER)
                .scroll(false, false).children(name, tool(Landmarks.SHEET_NEW, Icon.NEW, "New").node());
        Node all = gui.column().width(Length.FILL).gap(Length.rem(.15f)).alignItems(AlignItems.STRETCH).scroll(false, false);
        lines = all.keyed(Line::id, this::line);
        bringBack = button(Landmarks.SHEET_BRING_BACK, "", Button.Kind.SECONDARY);
        bringBack.node().visible(false);
        Node under = gui.row().width(Length.FILL).gap(Length.rem(.5f)).padding(Length.rem(.4f), Length.rem(1.8f)).scroll(false, false)
                .children(tool(Landmarks.SHEET_ADD, Icon.PLUS, "Add a line").node(), bringBack.node());
        Node list = gui.column().width(Length.FILL).height(Length.grow(1)).padding(Length.rem(.4f))
                .alignItems(AlignItems.STRETCH).scroll(false, true).children(all, under);
        Node left = gui.column().width(Length.FILL).height(Length.FILL).padding(Length.rem(.6f)).gap(Length.rem(.5f))
                .alignItems(AlignItems.STRETCH).background(Role.CHROME).scroll(false, false)
                .children(header, list, note("Type \\cap ∩   \\cup ∪   \\cut ∖   <= ≤   ^2 ²   \\grad ∇").padding(Length.rem(.4f)));

        undo = tool(Intent.Command.UNDO.landmark(), Icon.UNDO, "Undo");
        redo = tool(Intent.Command.REDO.landmark(), Icon.REDO, "Redo");
        IconButton fit = tool(Intent.Command.FIT.landmark(), AlgCadIcon.FIT, "Fit");
        picture = gui.column().width(Length.FILL).height(Length.FILL).padding(Length.rem(1)).alignItems(AlignItems.START)
                .scroll(false, false).children(gui.row().gap(Length.rem(.5f)).children(undo.node(), redo.node(), fit.node()),
                        gui.box().height(Length.grow(1)).width(Length.rem(1)).hitInert(true));
        play = tool(Intent.Command.PLAY.landmark(), Icon.PLAY, "Play");
        time = new Slider(gui, 0).name(Landmarks.TIME).undoable(false);
        time.node().width(Length.grow(1));
        gui.landmark(Landmarks.TIME, time.node());
        timeSaid = gui.text("").textSize(SMALL).textColor(Role.INK).width(Length.rem(6)).wordWrap(false);
        gui.landmark(Landmarks.TIME_SAID, timeSaid);
        player = gui.row().width(Length.FILL).gap(Length.rem(.6f)).alignItems(AlignItems.CENTER).scroll(false, false)
                .children(play.node(), tool(Intent.Command.START.landmark(), Icon.STEP_BACK, "Back to start").node(), time.node(), timeSaid);
        gui.landmark(Landmarks.PLAYER, player);
        player.visible(false);
        picture.append(player);
        gui.landmark(Landmarks.PICTURE, picture);

        tiles = new Tiles(gui, Styles.of(settings));
        pages = new Tabs(gui).name(Landmarks.PAGES).closable(false).crossfade(TURNED);
        pages.add("Shapes", page().children(heading("New shape"), buttons(0, 6), heading("Combine"), buttons(6, 10), heading("Transform"),
                buttons(10, 13)));
        pages.add("Display", page().children(heading("Show the model as"), tiles.node()));
        gui.landmark(Landmarks.PAGE_SHAPES, pages.header(0));
        gui.landmark(Landmarks.PAGE_DISPLAY, pages.header(1));
        Node right = pages.node();

        Sides body = new Sides(gui, left, width(settings, Landmarks.PANEL_LEFT, Length.rem(37.5f)), Length.rem(20), picture,
                right, width(settings, Landmarks.PANEL_RIGHT, Length.rem(16)), Length.rem(13));
        gui.landmark(Landmarks.LINES, left);
        gui.landmark(Landmarks.TOOLS, right);
        gui.root().direction(Direction.COLUMN).background(Role.PAGE).children(titleBar.node(), body.node(), status.node());
    }

    /** One page of the right panel. */
    private Node page() {
        return gui.column().padding(Length.rem(1)).gap(Length.rem(.6f)).alignItems(AlignItems.STRETCH).background(Role.CHROME)
                .scroll(false, true);
    }

    /** As wide as the person last made it, or else {@code usual}. */
    private static Length width(Settings settings, String panel, Length usual) {
        float dp = Widths.of(settings, panel);
        return dp > 0 ? Length.dp(dp) : usual;
    }

    /** What the File menu holds. Each line does what its chord does, and says which that is. */
    void files(Sender<Intent> intents) {
        titleBar.menu(Landmarks.FILE, "File", Menu.builder()
                .item("New", intents, new Intent(Intent.Command.NEW)).command("file.new")
                .item("Open…", intents, new Intent(Intent.Command.OPEN)).command("file.open")
                .separator()
                .item("Save", intents, new Intent(Intent.Command.SAVE)).command("file.save")
                .item("Save as…", intents, new Intent(Intent.Command.SAVE_AS)).command("file.save-as")
                .build());
    }

    void says(Sender<Focused> focused, Sender<Stepped> stepped, Sender<Nudged> nudged, Sender<Carried> carried, Sender<Dropped> dropped) {
        this.focused = focused;
        this.stepped = stepped;
        this.nudged = nudged;
        this.carried = carried;
        this.dropped = dropped;
    }

    Tabs pages() {
        return pages;
    }

    Tiles tiles() {
        return tiles;
    }

    Node picture() {
        return picture;
    }

    boolean playable() {
        return playable;
    }

    /** What is said beside the time's slider. */
    String timeSaid() {
        return said;
    }

    /** @param part how much of its time is past, or below 0 to leave the slider where it is */
    void plays(boolean any, boolean on, float part, double at, double of) {
        playable = any;
        player.visible(any);
        if (!any) {
            return;
        }
        play.icon(on ? Icon.PAUSE : Icon.PLAY).label(on ? "Pause" : "Play");
        if (part >= 0) {
            time.show(part);
        }
        said = (int) at + " s of " + (int) of + " s";
        timeSaid.text(said);
    }

    TextField field(int line) {
        Row row = rows.get(line);
        return row == null ? null : row.field;
    }

    /** What a line is dragged by. */
    Node number(int line) {
        return rows.get(line).number;
    }

    /** The person typed this, so the field is not to be given it. */
    void typed(int line, String text) {
        Row row = rows.get(line);
        if (row != null) {
            row.text = text;
        }
    }

    boolean given(int line, String text) {
        Row row = rows.get(line);
        return row == null || text.equals(row.text);
    }

    private Button button(String landmark, String label, Button.Kind kind) {
        Button b = new Button(gui, label).kind(kind).name(landmark);
        gui.landmark(landmark, b.node());
        return b;
    }

    private IconButton icon(String landmark, IconSource icon, String label) {
        IconButton b = new IconButton(gui, icon, label).name(landmark).ink(Role.INK);
        gui.landmark(landmark, b.node());
        return b;
    }

    /** One that is its icon alone. Its label is what it is called to a script and a screen reader. */
    private IconButton tool(String landmark, IconSource icon, String label) {
        IconButton b = icon(landmark, icon, label).size(Length.rem(2.1f), Length.rem(1.1f));
        b.node().border(Shape.HAIRLINE, Role.LINE);
        return b;
    }

    private static IconSource icon(Making m) {
        return switch (m) {
            case BALL -> AlgCadIcon.BALL;
            case BOX -> AlgCadIcon.BOX;
            case CYLINDER -> AlgCadIcon.CYLINDER;
            case CONE -> AlgCadIcon.CONE;
            case RING -> AlgCadIcon.RING;
            case GYROID -> AlgCadIcon.GYROID;
            case JOIN -> AlgCadIcon.JOIN;
            // The suite's own CUT is a pair of scissors.
            case CUT -> AlgCadIcon.TAKE_AWAY;
            case OVERLAP -> AlgCadIcon.OVERLAP;
            case BLEND -> AlgCadIcon.BLEND;
            case MOVE -> Icon.PAN;
            case TURN -> Icon.ROTATE;
            case SCALE -> Icon.SCALE;
        };
    }

    /** The buttons from one to before another, three beside each other. */
    private Node buttons(int from, int to) {
        Node all = gui.column().width(Length.FILL).gap(Length.rem(.4f)).alignItems(AlignItems.STRETCH);
        for (int i = from; i < to; i += 3) {
            Node row = gui.row().width(Length.FILL).gap(Length.rem(.4f)).scroll(false, false);
            for (int j = i; j < i + 3; j++) {
                if (j >= to) {
                    row.append(gui.box().width(Length.grow(1)).height(Length.rem(1)));
                    continue;
                }
                Making m = Making.values()[j];
                IconButton b = icon(Landmarks.MAKE + m.name().toLowerCase(java.util.Locale.ROOT), icon(m), m.label)
                        .tile(Length.rem(4.4f), Length.rem(1.5f));
                b.node().width(Length.grow(1));
                makes.put(m, b);
                row.append(b.node());
            }
            all.append(row);
        }
        return all;
    }

    private Node heading(String text) {
        return gui.text(text).textSize(SMALL).fontWeight(600).textColor(Role.DIM);
    }

    private Node note(String text) {
        return gui.text(text).textSize(SMALL).textColor(Role.DIM).width(Length.FILL).wordWrap(false);
    }

    private Node line(Line l) {
        TextField field = new TextField(gui, l.text()).name(Landmarks.LINE + l.id()).wordWrap(false);
        // Its past is the drawing's, so it keeps none of its own (View#typed).
        field.history(new History());
        field.node().width(Length.grow(1)).font("mono").textSize(MATH);
        gui.landmark(Landmarks.LINE + l.id(), field.node());
        gui.hear(field.node(), NodeEvent.FOCUS, e -> {
            // Only the person's own move. The drafter knows of one it asked for, and hearing of it after another click it would go
            // back, whose answer would undo that click, and so on without end.
            if (e.gained() && e.cause() != FocusCause.PROGRAM) {
                went(l.id());
            }
        });
        gui.claim(field.node(), Shortcut.of(Key.UP), ClaimScope.FOCUSED, stepped, new Stepped(l.id(), -1));
        gui.claim(field.node(), Shortcut.of(Key.DOWN), ClaimScope.FOCUSED, stepped, new Stepped(l.id(), 1));
        gui.claim(field.node(), Shortcut.of(Key.UP, Modifier.ALT), ClaimScope.FOCUSED, nudged, new Nudged(l.id(), -1));
        gui.claim(field.node(), Shortcut.of(Key.DOWN, Modifier.ALT), ClaimScope.FOCUSED, nudged, new Nudged(l.id(), 1));
        Node number = gui.text("").textSize(SMALL).textColor(Role.FAINT).width(Length.rem(1.4f)).padding(Length.rem(.4f), Length.ZERO);
        gui.landmark(Landmarks.MOVE + l.id(), number);
        gui.cursor(number, CursorShape.GRAB);
        gui.hear(number, NodeEvent.STATE, state -> number.textColor(state == InteractionState.NORMAL ? Role.FAINT : Role.INK));
        gui.hear(number, NodeEvent.DRAG, d -> carry(l.id(), d));
        IconButton remove = new IconButton(gui, Icon.TRASH, "Remove the line").name(Landmarks.REMOVE + l.id())
                .size(Length.rem(1.8f), Length.rem(1)).ink(Role.FAINT);
        // Tab goes from line to line. The keys for this are Ctrl+D.
        gui.focusable(remove.node(), false);
        gui.landmark(Landmarks.REMOVE + l.id(), remove.node());
        Node note = note("").visible(false);
        gui.landmark(Landmarks.NOTE + l.id(), note);
        Node under = gui.column().width(Length.FILL).gap(Length.rem(.35f)).alignItems(AlignItems.STRETCH);
        Row row = new Row(field, number, note, under);
        row.text = l.text();
        Node whole = gui.column().width(Length.FILL).gap(Length.rem(.25f)).alignItems(AlignItems.STRETCH).children(
                gui.row().width(Length.FILL).gap(Length.rem(.4f)).alignItems(AlignItems.CENTER).scroll(false, false)
                        .children(number, field.node(), remove.node()),
                gui.column().width(Length.FILL).padding(Length.ZERO, Length.rem(2.2f)).alignItems(AlignItems.STRETCH)
                        .gap(Length.rem(.35f)).children(note, under));
        built.put(whole, row);
        return whole;
    }

    /** The person went to a line. */
    private void went(int line) {
        if (line != (went.isEmpty() ? current : went.getLast())) {
            went.add(line);
        }
        focused.send(new Focused(line));
    }

    /** A line's number is dragged: the line goes where the pointer takes it, and the others make room. */
    private void carry(int line, DragEvent d) {
        switch (d.phase()) {
            case START -> {
                List<Integer> others = new ArrayList<>(order);
                int from = others.indexOf(line);
                if (from < 0) {
                    return;   // on its way out
                }
                others.remove(from);
                carry = new Carry(line, others, from, d.y(), from);
                // The press took the keyboard from the line that had it, which keeps it, and its sliders, until this one is let
                // go of: closing them would move the lines from under the pointer.
                Row on = rows.get(went.isEmpty() ? current : went.getLast());
                if (on != null) {
                    gui.focus(on.field.node());
                }
            }
            case MOVE -> {
                if (carry == null) {
                    return;
                }
                int to = slot(carry, d.y() - carry.y());
                if (to != carry.at()) {
                    carry = new Carry(line, carry.others(), carry.from(), carry.y(), to);
                    carried.send(new Carried(line, to == carry.others().size() ? Place.LAST : carry.others().get(to)));
                }
            }
            case END -> {
                if (carry != null) {
                    carry = null;
                    dropped.send(new Dropped(line));
                    if (rows.containsKey(line)) {
                        gui.focus(rows.get(line).field.node());
                        went(line);
                    }
                }
            }
        }
    }

    /**
     * How many of the others are above a line {@code by} pixels from where it was taken hold of: the place nearest to there.
     * It goes by how high they are and never by where, since they are drawn sliding out of the way, and would be chased.
     */
    private int slot(Carry c, float by) {
        int step = by < 0 ? -1 : 1;
        int at = c.from();
        float past = 0;
        while (step < 0 ? at > 0 : at < c.others().size()) {
            Node next = lines.node(c.others().get(step < 0 ? at - 1 : at));
            float high = next == null ? 0 : next.layout().rect().h();
            if (Math.abs(by) < past + high / 2) {
                break;
            }
            past += high;
            at += step;
        }
        return at;
    }

    private Node slide(Row row, Slide s) {
        Slider slider = new Slider(gui, s.part()).name(Landmarks.NUMBER + s.line() + "." + s.which()).undoable(false);
        slider.node().width(Length.grow(1));
        gui.landmark(Landmarks.NUMBER + s.line() + "." + s.which(), slider.node());
        Node word = gui.text(s.text()).textSize(SMALL).textColor(Role.INK).font("mono").width(Length.rem(4));
        row.sliders.put(s.which(), slider);
        row.words.put(s.which(), word);
        return gui.row().width(Length.FILL).gap(Length.rem(.5f)).alignItems(AlignItems.CENTER).scroll(false, false)
                .children(word, slider.node());
    }

    /**
     * @param behind   whether the person has typed since what this has in it, so that no field is to be written
     * @param dragging the slider being dragged, which shows where the pointer is and not where the drawing is
     */
    void show(Board b, boolean behind, String dragging) {
        titleBar.title(b.name());
        name.text(b.name().isEmpty() ? "untitled" : b.name());
        if (b.previous() != null) {
            bringBack.label("Bring back " + (b.previous().isEmpty() ? "the last drawing" : shortened(b.previous())));
        }
        bringBack.node().visible(b.previous() != null);
        Set<String> shapes = new HashSet<>();
        Set<String> functions = new HashSet<>();
        for (Line l : b.lines()) {
            Matcher m = DEFINES.matcher(l.text());
            Reading.Kind kind = b.reading().kinds().get(l.id());
            if (m.matches() && (kind == Reading.Kind.SHAPE || kind == Reading.Kind.FUNCTION || kind == Reading.Kind.FIELD)) {
                (kind == Reading.Kind.SHAPE ? shapes : functions).add(m.group(1));
            }
        }
        boolean gone = rows.keySet().removeIf(id -> b.lines().stream().noneMatch(l -> l.id() == id));
        // Before any line is built: one that comes back after its old field has gone answers to the same name.
        built.entrySet().removeIf(e -> {
            boolean left = !rows.containsValue(e.getValue()) && e.getKey().layout() == NodeLayout.ABSENT;
            if (left) {
                e.getValue().field.close();
            }
            return left;
        });
        order = b.lines().stream().map(Line::id).toList();
        int[] n = {0};
        lines.reconcile(b.lines(), (l, node) -> {
            Row row = built.get(node);
            rows.put(l.id(), row);
            show(b, l, row, ++n[0], behind, dragging, shapes, functions);
        });
        makes.forEach((m, button) -> button.enabled(b.reading().drawn().stream().filter(d -> !d.startsWith("#")).count() >= m.takes));
        undo.enabled(b.undo().past() > 0);
        redo.enabled(b.undo().next() > 0);
        List<String> drawn = new ArrayList<>(b.reading().drawn().stream().map(d -> d.startsWith("#") ? "a shape with no name" : d).toList());
        b.reading().motion().ifPresent(m -> drawn.add(m.name()));
        status.text(Landmarks.STATUS_DRAWN, b.blank() ? "Nothing to draw yet" : drawn.isEmpty() ? b.reading().program().isPresent() ? "Drawn: what could last be read" : "Nothing drawn" : "Drawn: " + String.join(", ", drawn));
        status.text(Landmarks.STATUS_MESSAGE, b.message());
        // Only when the drafter moved the person somewhere, or took a line away under the pointer, never because a click has
        // not reached it yet. Nor when it only answers a click: the keyboard is there already, or on a line clicked since.
        if (b.current() != current || gone) {
            current = b.current();
            int answered = went.lastIndexOf(current);
            if (answered >= 0) {
                went.subList(0, answered + 1).clear();
            } else {
                went.clear();
            }
            if (answered < 0 || gone) {
                gui.focus(rows.get(current).field.node());
            }
        }
    }

    private static String shortened(String name) {
        return name.length() <= 30 ? name : name.substring(0, 29).stripTrailing() + Ellipsis.MARK;
    }

    private void show(Board b, Line l, Row row, int n, boolean behind, String dragging, Set<String> shapes, Set<String> functions) {
        row.number.text("" + n);
        if (!behind && !l.text().equals(row.text)) {
            row.text = l.text();
            int caret = changed(row.field.text(), l.text());
            row.field.text(l.text()).caret(caret);
            row.field.history().clear();
        }
        row.field.setSpans(spans(row.field.text(), b.reading().kinds().get(l.id()), shapes, functions));
        Reading.Note said = b.reading().notes().get(l.id());
        if (said != null) {
            row.note.text(said.text()).textColor(said.alert() ? Role.DANGER : Role.DIM);
        }
        row.note.visible(said != null);
        List<Slide> slides = new ArrayList<>();
        if (l.id() == b.current()) {
            for (int i = 0; i < b.numbers().size(); i++) {
                Board.Number number = b.numbers().get(i);
                slides.add(new Slide(l.id(), i, number.number().text(), (float) number.number().part(number.most())));
            }
        }
        row.slides.reconcile(slides, (s, node) -> {
            row.words.get(s.which()).text(s.text());
            Slider slider = row.sliders.get(s.which());
            if (!slider.address().equals(dragging)) {
                slider.show(s.part());
            }
        });
    }

    /** Where in {@code now} what is different from {@code was} ends: where the person's eyes are. */
    static int changed(String was, String now) {
        int most = Math.min(was.length(), now.length());
        int before = 0;
        while (before < most && was.charAt(before) == now.charAt(before)) {
            before++;
        }
        int after = 0;
        while (after < most - before && was.charAt(was.length() - 1 - after) == now.charAt(now.length() - 1 - after)) {
            after++;
        }
        return now.length() - after;
    }

    /** What each name does, by its colour. */
    private static List<Span> spans(String text, Reading.Kind kind, Set<String> shapes, Set<String> functions) {
        if (kind == Reading.Kind.REMARK) {
            return List.of(Span.foreground(0, text.length(), Role.DIM));
        }
        List<Span> out = new ArrayList<>();
        Matcher m = WORD.matcher(text);
        while (m.find()) {
            if (m.group("particle") != null) {
                out.add(Span.foreground(m.start(), m.end(), Look.PARTICLE));
                continue;
            }
            String name = m.group("name");
            if (name == null) {
                continue;
            }
            Role role = kind == Reading.Kind.PARTICLE && Set.of("at", "t").contains(name) ? Role.DIM : shapes.contains(name) ? Look.SHAPE : functions.contains(name) ? Look.FUNCTION
                    : Set.of("x", "y", "z").contains(name) ? Role.DIM
                    : Set.of("sin", "cos", "exp", "abs", "sqrt", "move", "turn", "scale", "blend", "volume").contains(name) ? Role.INK
                    : Look.NUMBER;
            out.add(Span.foreground(m.start(), m.end(), role));
        }
        return out;
    }
}
