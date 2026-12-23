package sibarum.distinctions;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.LayoutEnums.Direction;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Cue;
import dev.vexelray.gui.widget.StatusBar;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.gui.widget.TitleBar;
import sibarum.distinctions.core.Board;
import sibarum.distinctions.core.Board.Standing;
import sibarum.distinctions.core.Examples;
import sibarum.distinctions.core.Explain;
import sibarum.distinctions.core.Picked;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The window: the examples and a key on the left, the graph in the middle, what is picked on the right, and a status
 * line under all of it. It decides nothing: every word here is the last {@link Board}'s.
 */
final class Ui {

    private final Gui gui;
    private final Motion motion;
    private final TitleBar titleBar;
    private final StatusBar status;
    private final Canvas canvas;
    private final Map<String, Button> examples = new LinkedHashMap<>();
    private final Node name;
    private final Node about;
    private final Node picked;
    private final Node standing;
    private final TextField value;
    private final Button letGo;
    private final Button exchange;
    private final Node steps;
    /** What was picked, and what the field was last given to show, so that what the person is typing is left alone. */
    private Picked was = Picked.NOTHING;
    private String shown = "";

    Ui(Gui gui, Motion motion, TitleBar titleBar) {
        this.gui = gui;
        this.motion = motion;
        this.titleBar = titleBar;
        canvas = new Canvas(gui);

        status = new StatusBar(gui)
                .slot(Landmarks.STATUS_SUMMARY, StatusBar.Side.LEFT, "")
                .slot(Landmarks.STATUS_MESSAGE, StatusBar.Side.RIGHT, "");
        gui.landmark(Landmarks.STATUS, status.node());
        gui.landmark(Landmarks.STATUS_SUMMARY, status.slot(Landmarks.STATUS_SUMMARY));
        gui.landmark(Landmarks.STATUS_MESSAGE, status.slot(Landmarks.STATUS_MESSAGE));

        // ---------------------------------------------------------------- the left: what to look at, and a key
        Node list = gui.column().width(Length.FILL).gap(Length.rem(.2f)).alignItems(AlignItems.STRETCH);
        for (Examples.Example e : Examples.ALL) {
            Button b = new Button(gui, e.name()).kind(Button.Kind.GHOST).name(Landmarks.EXAMPLE + e.key());
            gui.landmark(Landmarks.EXAMPLE + e.key(), b.node());
            examples.put(e.key(), b);
            list.append(b.node());
        }
        Node key = gui.column().width(Length.FILL).gap(Length.rem(.45f)).alignItems(AlignItems.STRETCH);
        for (Standing s : Standing.values()) {
            key.append(gui.row().gap(Length.rem(.55f)).alignItems(AlignItems.CENTER).children(
                    gui.box().size(Length.rem(1.3f), Length.rem(.85f)).corner(Length.rem(.2f))
                            .background(s == Standing.GIVEN ? Look.GIVEN_FILL : Role.PAGE)
                            .border(Length.dp(1.5f), Canvas.tone(s)),
                    note(s.word())));
        }
        key.append(note("An arrow is the way a value went; a wire without one only had to agree. ⇄ is a pair whose sides you may exchange.")
                .width(Length.FILL).wordWrap(true));
        Node left = panel(13.5f).children(heading("Examples"), list, heading("Key"), key);

        // ---------------------------------------------------------------- the middle: the graph
        name = gui.text("").textSize(Type.TITLE).fontWeight(600).textColor(Role.INK).width(Length.grow(1));
        gui.landmark(Landmarks.NAME, name);
        about = gui.text("").textSize(Type.BODY).textColor(Role.DIM).width(Length.FILL).wordWrap(true);
        gui.landmark(Landmarks.ABOUT, about);
        Button tidy = new Button(gui, "Tidy").kind(Button.Kind.SECONDARY).name(Landmarks.TIDY);
        gui.landmark(Landmarks.TIDY, tidy.node());
        Node header = gui.column().width(Length.FILL).padding(Length.rem(1), Length.rem(1.4f)).gap(Length.rem(.4f))
                .alignItems(AlignItems.STRETCH)
                .children(gui.row().gap(Length.rem(1)).alignItems(AlignItems.CENTER).children(name, tidy.node()), about);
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
        letGo = new Button(gui, "Let go").kind(Button.Kind.SECONDARY).name(Landmarks.LET_GO).enabled(false);
        gui.landmark(Landmarks.LET_GO, letGo.node());
        exchange = new Button(gui, "Exchange sides").kind(Button.Kind.SECONDARY).name(Landmarks.EXCHANGE).enabled(false);
        gui.landmark(Landmarks.EXCHANGE, exchange.node());
        steps = gui.text("").textSize(Type.BODY).textColor(Role.INK).width(Length.FILL).wordWrap(true);
        gui.landmark(Landmarks.STEPS, steps);
        Node right = panel(19).children(picked, standing, heading("Give it a value"), value.node(),
                gui.row().gap(Length.rem(.6f)).children(letGo.node(), exchange.node()), heading("How it is reached"), steps);

        gui.root().direction(Direction.COLUMN).background(Role.PAGE).children(titleBar.node(),
                gui.row().width(Length.FILL).height(Length.grow(1)).alignItems(AlignItems.STRETCH).scroll(false, false)
                        .children(left, middle, right),
                status.node());
    }

    private Node panel(float rem) {
        return gui.column().width(Length.rem(rem)).height(Length.FILL).padding(Length.rem(1)).gap(Length.rem(.7f))
                .alignItems(AlignItems.STRETCH).background(Role.CHROME).scroll(false, true);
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
        name.text(b.name());
        about.text(b.about());
        examples.forEach((key, button) -> button.kind(key.equals(b.example()) ? Button.Kind.PRIMARY : Button.Kind.GHOST));

        String title = Explain.title(b);
        picked.text(title.isEmpty() ? "Nothing picked" : title);
        standing.text(Explain.standing(b));
        steps.text(String.join("\n", Explain.steps(b)));
        boolean place = b.picked().isPlace();
        String given = place ? b.graph().place(b.picked().id()).given().map(Object::toString).orElse("") : "";
        boolean moved = !b.picked().equals(was);
        value.readOnly(!place);
        if (moved || !given.equals(shown)) {
            value.text(given);
        }
        if (moved && place) {
            // Pick and type: a value is what a place is most often picked to be given.
            gui.focus(value.node());
            value.select(0, given.length());
        }
        was = b.picked();
        shown = given;
        letGo.enabled(!given.isEmpty());
        exchange.enabled(b.exchangeable().isPresent());

        status.text(Landmarks.STATUS_SUMMARY, b.summary());
        status.text(Landmarks.STATUS_MESSAGE, b.message());
        if (b.alert()) {
            motion.cues.play(status.node(), Cue.ring(Role.DANGER, 2));
        }
    }
}
