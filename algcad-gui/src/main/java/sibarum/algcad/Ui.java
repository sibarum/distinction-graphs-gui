package sibarum.algcad;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Keyed;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.edit.History;
import dev.vexelray.gui.core.input.ClaimScope;
import dev.vexelray.gui.core.input.FocusCause;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.LayoutEnums.Direction;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.layout.NodeLayout;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.core.text.Ellipsis;
import dev.vexelray.gui.core.text.Span;
import dev.vexelray.gui.icons.Icon;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.IconButton;
import dev.vexelray.gui.widget.Slider;
import dev.vexelray.gui.widget.StatusBar;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.gui.widget.TitleBar;
import sibarum.algcad.LineMessages.Focused;
import sibarum.algcad.LineMessages.Stepped;
import sibarum.algcad.core.Board;
import sibarum.algcad.core.Making;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Reading;
import sibarum.atchung.Sender;
import sibarum.tactroller.api.Key;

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

    private final Gui gui;
    private final TitleBar titleBar;
    private final StatusBar status;
    private final Keyed<Line> lines;
    private final Map<Integer, Row> rows = new HashMap<>();
    /** Those and the ones still fading out: a line undone back in that time gets its old node, and so its old row. */
    private final Map<Node, Row> built = new HashMap<>();
    private final Map<Making, Button> makes = new HashMap<>();
    private final Node name;
    private final Button bringBack;
    private final Button undo;
    private final Button redo;
    private final Node picture;
    private final Node player;
    private final Button play;
    private final Slider time;
    private final Node timeSaid;
    private String said = "";
    private boolean playable;
    private Sender<Focused> focused;
    private Sender<Stepped> stepped;
    /** The line the drafter last said the person is on. */
    private int current = -1;
    /** The lines the person has gone to since, which it has yet to say. */
    private final List<Integer> went = new ArrayList<>();

    Ui(Gui gui, TitleBar titleBar) {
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
                .scroll(false, false).children(name, button(Landmarks.SHEET_NEW, "New", Button.Kind.SECONDARY).node());
        Node all = gui.column().width(Length.FILL).gap(Length.rem(.15f)).alignItems(AlignItems.STRETCH).scroll(false, false);
        lines = all.keyed(Line::id, this::line);
        bringBack = button(Landmarks.SHEET_BRING_BACK, "", Button.Kind.SECONDARY);
        bringBack.node().visible(false);
        Node under = gui.row().width(Length.FILL).gap(Length.rem(.5f)).padding(Length.rem(.4f), Length.rem(1.8f)).scroll(false, false)
                .children(button(Landmarks.SHEET_ADD, "Add a line", Button.Kind.SECONDARY).node(), bringBack.node());
        Node list = gui.column().width(Length.FILL).height(Length.grow(1)).padding(Length.rem(.4f))
                .alignItems(AlignItems.STRETCH).scroll(false, true).children(all, under);
        Node left = gui.column().width(Length.rem(37.5f)).height(Length.FILL).padding(Length.rem(.6f)).gap(Length.rem(.5f))
                .alignItems(AlignItems.STRETCH).background(Role.CHROME).scroll(false, false)
                .children(header, list, note("Type \\cap ∩   \\cup ∪   \\cut ∖   <= ≤   ^2 ²   \\grad ∇").padding(Length.rem(.4f)));

        undo = button(Intent.Command.UNDO.landmark(), "Undo", Button.Kind.SECONDARY);
        redo = button(Intent.Command.REDO.landmark(), "Redo", Button.Kind.SECONDARY);
        Button fit = button(Intent.Command.FIT.landmark(), "Fit", Button.Kind.SECONDARY);
        picture = gui.column().width(Length.grow(1)).height(Length.FILL).padding(Length.rem(1)).alignItems(AlignItems.START)
                .scroll(false, false).children(gui.row().gap(Length.rem(.5f)).children(undo.node(), redo.node(), fit.node()),
                        gui.box().height(Length.grow(1)).width(Length.rem(1)).hitInert(true));
        play = button(Intent.Command.PLAY.landmark(), "Play", Button.Kind.SECONDARY);
        play.node().width(Length.rem(4.5f));
        time = new Slider(gui, 0).name(Landmarks.TIME).undoable(false);
        time.node().width(Length.grow(1));
        gui.landmark(Landmarks.TIME, time.node());
        timeSaid = gui.text("").textSize(SMALL).textColor(Role.INK).width(Length.rem(6)).wordWrap(false);
        gui.landmark(Landmarks.TIME_SAID, timeSaid);
        player = gui.row().width(Length.FILL).gap(Length.rem(.6f)).alignItems(AlignItems.CENTER).scroll(false, false)
                .children(play.node(), button(Intent.Command.START.landmark(), "Back to start", Button.Kind.SECONDARY).node(), time.node(), timeSaid);
        gui.landmark(Landmarks.PLAYER, player);
        player.visible(false);
        picture.append(player);
        gui.landmark(Landmarks.PICTURE, picture);

        Node right = gui.column().width(Length.rem(16)).height(Length.FILL).padding(Length.rem(1)).gap(Length.rem(.6f))
                .alignItems(AlignItems.STRETCH).background(Role.CHROME).scroll(false, true);
        right.children(heading("New shape"), buttons(0, 6), heading("Combine"), buttons(6, 10), heading("Transform"), buttons(10, 13));

        Node body = gui.row().width(Length.FILL).height(Length.grow(1)).alignItems(AlignItems.STRETCH).scroll(false, false)
                .children(left, picture, right);
        gui.root().direction(Direction.COLUMN).background(Role.PAGE).children(titleBar.node(), body, status.node());
    }

    void says(Sender<Focused> focused, Sender<Stepped> stepped) {
        this.focused = focused;
        this.stepped = stepped;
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
        play.label(on ? "Pause" : "Play");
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
                Button b = button(Landmarks.MAKE + m.name().toLowerCase(java.util.Locale.ROOT), m.label, Button.Kind.SECONDARY);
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
                if (l.id() != (went.isEmpty() ? current : went.getLast())) {
                    went.add(l.id());
                }
                focused.send(new Focused(l.id()));
            }
        });
        gui.claim(field.node(), Shortcut.of(Key.UP), ClaimScope.FOCUSED, stepped, new Stepped(l.id(), -1));
        gui.claim(field.node(), Shortcut.of(Key.DOWN), ClaimScope.FOCUSED, stepped, new Stepped(l.id(), 1));
        Node number = gui.text("").textSize(SMALL).textColor(Role.FAINT).width(Length.rem(1.4f));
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
        int[] n = {0};
        lines.reconcile(b.lines(), (l, node) -> {
            Row row = built.get(node);
            rows.put(l.id(), row);
            show(b, l, row, ++n[0], behind, dragging, shapes, functions);
        });
        built.entrySet().removeIf(e -> !rows.containsValue(e.getValue()) && e.getKey().layout() == NodeLayout.ABSENT);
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
            row.field.text(l.text());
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
