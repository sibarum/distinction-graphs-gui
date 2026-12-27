package sibarum.algcad;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Keyed;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.edit.History;
import dev.vexelray.gui.core.input.ClaimScope;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.LayoutEnums.Direction;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.core.text.Span;
import dev.vexelray.gui.widget.Button;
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
    private static final Pattern WORD = Pattern.compile("(?<name>\\p{L}[\\p{L}\\p{N}_&&[^²³]]*)|(?<number>\\d+(?:[./]\\d+)?)");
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
    private final Map<Making, Button> makes = new HashMap<>();
    private final Button undo;
    private final Button redo;
    private final Node picture;
    private Sender<Focused> focused;
    private Sender<Stepped> stepped;
    private int current = -1;

    Ui(Gui gui, TitleBar titleBar) {
        this.gui = gui;
        this.titleBar = titleBar;
        status = new StatusBar(gui).slot(Landmarks.STATUS_DRAWN, StatusBar.Side.LEFT, "")
                .slot(Landmarks.STATUS_MESSAGE, StatusBar.Side.RIGHT, "");
        gui.landmark(Landmarks.STATUS, status.node());
        gui.landmark(Landmarks.STATUS_DRAWN, status.slot(Landmarks.STATUS_DRAWN));
        gui.landmark(Landmarks.STATUS_MESSAGE, status.slot(Landmarks.STATUS_MESSAGE));

        Node list = gui.column().width(Length.FILL).height(Length.grow(1)).gap(Length.rem(.15f)).padding(Length.rem(.4f))
                .alignItems(AlignItems.STRETCH).scroll(false, true);
        lines = list.keyed(Line::id, this::line);
        Node left = gui.column().width(Length.rem(37.5f)).height(Length.FILL).padding(Length.rem(.6f)).gap(Length.rem(.5f))
                .alignItems(AlignItems.STRETCH).background(Role.CHROME).scroll(false, false)
                .children(list, note("Type \\cap ∩   \\cup ∪   \\cut ∖   <= ≤   ^2 ²").padding(Length.rem(.4f)));

        undo = button(Intent.Command.UNDO.landmark(), "Undo", Button.Kind.SECONDARY);
        redo = button(Intent.Command.REDO.landmark(), "Redo", Button.Kind.SECONDARY);
        Button fit = button(Intent.Command.FIT.landmark(), "Fit", Button.Kind.SECONDARY);
        picture = gui.column().width(Length.grow(1)).height(Length.FILL).padding(Length.rem(1)).alignItems(AlignItems.START)
                .scroll(false, false).children(gui.row().gap(Length.rem(.5f)).children(undo.node(), redo.node(), fit.node()));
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
            if (e.gained()) {
                focused.send(new Focused(l.id()));
            }
        });
        gui.claim(field.node(), Shortcut.of(Key.UP), ClaimScope.FOCUSED, stepped, new Stepped(l.id(), -1));
        gui.claim(field.node(), Shortcut.of(Key.DOWN), ClaimScope.FOCUSED, stepped, new Stepped(l.id(), 1));
        Node number = gui.text("").textSize(SMALL).textColor(Role.FAINT).width(Length.rem(1.4f));
        Node note = note("").visible(false);
        gui.landmark(Landmarks.NOTE + l.id(), note);
        Node under = gui.column().width(Length.FILL).gap(Length.rem(.35f)).alignItems(AlignItems.STRETCH);
        Row row = new Row(field, number, note, under);
        row.text = l.text();
        rows.put(l.id(), row);
        return gui.column().width(Length.FILL).gap(Length.rem(.25f)).alignItems(AlignItems.STRETCH).children(
                gui.row().width(Length.FILL).gap(Length.rem(.4f)).alignItems(AlignItems.CENTER).scroll(false, false)
                        .children(number, field.node()),
                gui.column().width(Length.FILL).padding(Length.ZERO, Length.rem(2.2f)).alignItems(AlignItems.STRETCH)
                        .gap(Length.rem(.35f)).children(note, under));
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
        // The first remark is what the drawing is called.
        titleBar.title(b.lines().stream().map(l -> l.text().strip()).filter(t -> t.startsWith("#")).findFirst()
                .map(t -> t.replaceFirst("^#+\\s*", "")).orElse(""));
        Set<String> shapes = new HashSet<>();
        Set<String> functions = new HashSet<>();
        for (Line l : b.lines()) {
            Matcher m = DEFINES.matcher(l.text());
            Reading.Kind kind = b.reading().kinds().get(l.id());
            if (m.matches() && (kind == Reading.Kind.SHAPE || kind == Reading.Kind.FUNCTION)) {
                (kind == Reading.Kind.SHAPE ? shapes : functions).add(m.group(1));
            }
        }
        rows.keySet().removeIf(id -> b.lines().stream().noneMatch(l -> l.id() == id));
        int[] n = {0};
        lines.reconcile(b.lines(), (l, node) -> show(b, l, rows.get(l.id()), ++n[0], behind, dragging, shapes, functions));
        makes.forEach((m, button) -> button.enabled(b.reading().drawn().stream().filter(d -> !d.startsWith("#")).count() >= m.takes));
        undo.enabled(b.undo().past() > 0);
        redo.enabled(b.undo().next() > 0);
        List<String> drawn = b.reading().drawn().stream().map(d -> d.startsWith("#") ? "a shape with no name" : d).toList();
        status.text(Landmarks.STATUS_DRAWN, drawn.isEmpty() ? b.reading().program().isPresent() ? "Drawn: what could last be read" : "Nothing drawn" : "Drawn: " + String.join(", ", drawn));
        status.text(Landmarks.STATUS_MESSAGE, b.message());
        // Only when the drafter moved the person somewhere, never because a click has not reached it yet.
        if (b.current() != current) {
            current = b.current();
            gui.focus(rows.get(current).field.node());
        }
    }

    private void show(Board b, Line l, Row row, int n, boolean behind, String dragging, Set<String> shapes, Set<String> functions) {
        if (row == null) {
            return;
        }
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
            String name = m.group("name");
            if (name == null) {
                continue;
            }
            Role role = shapes.contains(name) ? Look.SHAPE : functions.contains(name) ? Look.FUNCTION
                    : Set.of("x", "y", "z").contains(name) ? Role.DIM
                    : Set.of("sin", "cos", "exp", "abs", "sqrt", "move", "turn", "scale", "blend", "volume").contains(name) ? Role.INK
                    : Look.NUMBER;
            out.add(Span.foreground(m.start(), m.end(), role));
        }
        return out;
    }
}
