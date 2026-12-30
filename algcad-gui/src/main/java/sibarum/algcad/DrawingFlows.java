package sibarum.algcad;

import dev.vexelray.framework.core.Picked;
import dev.vexelray.framework.core.WindowOpened;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Slider;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.runtime.api.Flow;
import dev.vexelray.runtime.api.Flows;
import dev.vexelray.runtime.api.Retrigger;
import sibarum.algcad.Intent.Command;
import sibarum.algcad.LineMessages.Carried;
import sibarum.algcad.LineMessages.Dropped;
import sibarum.algcad.LineMessages.Focused;
import sibarum.algcad.LineMessages.Nudged;
import sibarum.algcad.LineMessages.Stepped;
import sibarum.algcad.PlayMessages.PlayTick;
import sibarum.algcad.core.Board;
import sibarum.algcad.core.DraftMessages.Add;
import sibarum.algcad.core.DraftMessages.After;
import sibarum.algcad.core.DraftMessages.BringBack;
import sibarum.algcad.core.DraftMessages.GoTo;
import sibarum.algcad.core.DraftMessages.LetGo;
import sibarum.algcad.core.DraftMessages.Make;
import sibarum.algcad.core.DraftMessages.Measured;
import sibarum.algcad.core.DraftMessages.New;
import sibarum.algcad.core.DraftMessages.Recall;
import sibarum.algcad.core.DraftMessages.Recalled;
import sibarum.algcad.core.DraftMessages.Redo;
import sibarum.algcad.core.DraftMessages.Remove;
import sibarum.algcad.core.DraftMessages.Step;
import sibarum.algcad.core.DraftMessages.Turn;
import sibarum.algcad.core.DraftMessages.Typed;
import sibarum.algcad.core.DraftMessages.Undo;
import sibarum.algcad.core.Drafter;
import sibarum.algcad.core.Drafter.State;
import sibarum.algcad.core.FileMessages.OpenFile;
import sibarum.algcad.core.FileMessages.SaveFile;
import sibarum.algcad.core.Making;
import sibarum.algcad.core.MoveMessages.Nudge;
import sibarum.algcad.core.MoveMessages.Place;
import sibarum.algcad.core.Recalls;
import sibarum.algcad.march.Shade;
import sibarum.algcad.march.Shaded;
import sibarum.algcad.march.Shades;

import java.util.Locale;

/** Everything the person can do, a method each. Whatever is asked ends at one of the {@link Drafter}'s steps, and each of those sends the whole {@link Board}. */
@Flows
final class DrawingFlows {

    static final String MAIN = "main.";
    static final String LINES = MAIN + Landmarks.LINE + "*";
    static final String NUMBERS = MAIN + Landmarks.NUMBER + "*";
    static final String MAKES = MAIN + Landmarks.MAKE + "*";
    static final String SHEETS = MAIN + Landmarks.SHEET + "*";
    static final String REMOVES = MAIN + Landmarks.REMOVE + "*";
    static final String DOES = MAIN + Landmarks.DO + "*";
    static final String TIME = MAIN + Landmarks.TIME;

    private DrawingFlows() {
    }

    /** <b>The board changed</b>, whoever asked. */
    static Flow showing() {
        return Flow.on(Board.class).then(Board.class, Flow.tell(View.class, DrawingFlows::show)).retrigger(Retrigger.RESTART);
    }

    /** <b>What is drawn is another shape</b>: a job makes its shader, and the last picture stays until it is there. It starts on
     * the measuring, so that the eye knows where to look, and not on the board, of which only the latest is sure to be heard. */
    static Flow shading() {
        return Flow.on(Measured.class)
                .then(Measured.class, Flow.read(View.class, DrawingFlows::needs))
                .then(Shade.class, Flow.work(Shades.class))
                .then(Shaded.class, Flow.tell(View.class, DrawingFlows::put))
                .retrigger(Retrigger.MANY);
    }

    /** <b>The window opens</b>, on the drawing as it was. */
    static Flow starting() {
        return Flow.on(WindowOpened.class)
                .then(WindowOpened.class, Flow.decide(DrawingFlows::recall))
                .then(Recall.class, Flow.work(Recalls.class))
                .then(Recalled.class, Flow.step(State.class, Drafter::recalled))
                .retrigger(Retrigger.IGNORE);
    }

    /** <b>A line is typed in.</b> */
    static Flow typing() {
        return Flow.on(TextField.Changed.class, LINES)
                .then(TextField.Changed.class, Flow.read(View.class, DrawingFlows::typed))
                .then(Typed.class, Flow.step(State.class, Drafter::typed))
                .retrigger(Retrigger.RESTART);
    }

    /** <b>Enter</b>: another line. */
    static Flow entering() {
        return Flow.on(TextField.Submitted.class, LINES)
                .then(TextField.Submitted.class, Flow.decide(DrawingFlows::after))
                .then(After.class, Flow.step(State.class, Drafter::after))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A line is clicked</b>, or tabbed to. */
    static Flow going() {
        return Flow.on(Focused.class)
                .then(Focused.class, Flow.decide(DrawingFlows::goTo))
                .then(GoTo.class, Flow.step(State.class, Drafter::goTo))
                .retrigger(Retrigger.MANY);
    }

    /** <b>Up or down</b>, in a line. */
    static Flow stepping() {
        return Flow.on(Stepped.class)
                .then(Stepped.class, Flow.decide(DrawingFlows::step))
                .then(Step.class, Flow.step(State.class, Drafter::step))
                .retrigger(Retrigger.MANY);
    }

    /** <b>Alt and up or down</b>, in a line: the line goes there. */
    static Flow nudging() {
        return Flow.on(Nudged.class)
                .then(Nudged.class, Flow.decide(DrawingFlows::nudge))
                .then(Nudge.class, Flow.step(State.class, Drafter::nudge))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A line is dragged</b> past another. */
    static Flow carrying() {
        return Flow.on(Carried.class)
                .then(Carried.class, Flow.decide(DrawingFlows::place))
                .then(Place.class, Flow.step(State.class, Drafter::place))
                .retrigger(Retrigger.MANY);
    }

    /** <b>And let go of.</b> */
    static Flow dropping() {
        return Flow.on(Dropped.class)
                .then(Dropped.class, Flow.decide(DrawingFlows::drop))
                .then(LetGo.class, Flow.step(State.class, Drafter::letGo))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A number is dragged.</b> */
    static Flow turning() {
        return Flow.on(Slider.Changed.class, NUMBERS)
                .then(Slider.Changed.class, Flow.read(View.class, DrawingFlows::turn))
                .then(Turn.class, Flow.step(State.class, Drafter::turn))
                .retrigger(Retrigger.RESTART);
    }

    /** <b>And let go of.</b> */
    static Flow lettingGo() {
        return Flow.on(Slider.Committed.class, NUMBERS)
                .then(Slider.Committed.class, Flow.read(View.class, DrawingFlows::letGo))
                .then(LetGo.class, Flow.step(State.class, Drafter::letGo))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A button that writes</b> a line. */
    static Flow making() {
        return Flow.on(Button.Pressed.class, MAKES)
                .then(Button.Pressed.class, Flow.decide(DrawingFlows::make))
                .then(Make.class, Flow.step(State.class, Drafter::make))
                .retrigger(Retrigger.MANY);
    }

    /** <b>Another drawing</b>, the last one back, or another line under these. */
    static Flow arranging() {
        return Flow.on(Button.Pressed.class, SHEETS)
                .then(Button.Pressed.class, Flow.decide(DrawingFlows::arrange))
                .then(New.class, Flow.step(State.class, Drafter::begin))
                .or(BringBack.class, Flow.step(State.class, Drafter::bringBack))
                .or(Add.class, Flow.step(State.class, Drafter::add))
                .retrigger(Retrigger.MANY);
    }

    /** <b>The button at the end of a line</b>: it goes. */
    static Flow removing() {
        return Flow.on(Button.Pressed.class, REMOVES)
                .then(Button.Pressed.class, Flow.decide(DrawingFlows::remove))
                .then(Remove.class, Flow.step(State.class, Drafter::remove))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A button that does something else</b>, which is the view's: undoing goes by way of the window's history. */
    static Flow pressing() {
        return Flow.on(Button.Pressed.class, DOES)
                .then(Button.Pressed.class, Flow.tell(View.class, DrawingFlows::pressed))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A file is chosen</b>, to open or to save in, or neither. */
    static Flow choosing() {
        return Flow.on(Picked.class).then(Picked.class, Flow.step(State.class, Drafter::picked)).retrigger(Retrigger.MANY);
    }

    /** <b>A chord</b>, a line of the File menu, or the window's history undoing. */
    static Flow commanding() {
        return Flow.on(Intent.class)
                .then(Intent.class, Flow.decide(DrawingFlows::asks))
                .then(Remove.class, Flow.step(State.class, Drafter::remove))
                .or(Undo.class, Flow.step(State.class, Drafter::undo))
                .or(Redo.class, Flow.step(State.class, Drafter::redo))
                .or(New.class, Flow.step(State.class, Drafter::begin))
                .or(OpenFile.class, Flow.step(State.class, Drafter::open))
                .or(SaveFile.class, Flow.step(State.class, Drafter::save))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A chord about the view alone.</b> */
    static Flow looking() {
        return Flow.on(Intent.class).then(Intent.class, Flow.tell(View.class, DrawingFlows::look)).retrigger(Retrigger.MANY);
    }

    /** <b>The time is dragged.</b> */
    static Flow seeking() {
        return Flow.on(Slider.Changed.class, TIME).then(Slider.Changed.class, Flow.tell(View.class, DrawingFlows::seek))
                .retrigger(Retrigger.RESTART);
    }

    /** <b>And let go of.</b> */
    static Flow sought() {
        return Flow.on(Slider.Committed.class, TIME).then(Slider.Committed.class, Flow.tell(View.class, DrawingFlows::timed))
                .retrigger(Retrigger.MANY);
    }

    /** <b>While it plays</b>, the time is said again. */
    static Flow playing() {
        return Flow.on(PlayTick.class).then(PlayTick.class, Flow.tell(View.class, DrawingFlows::tick)).retrigger(Retrigger.MANY);
    }

    // ------------------------------------------------------------------ the steps

    static void seek(View view, Slider.Changed c) {
        view.seek(c.value());
    }

    static void timed(View view, Slider.Committed c) {
        view.sought();
    }

    static void tick(View view, PlayTick t) {
        view.tick();
    }

    static void show(View view, Board b) {
        view.show(b);
    }

    static Shade needs(View view, Measured m) {
        return view.needs(m.of().program().orElse(null), m.of().point());
    }

    static void put(View view, Shaded s) {
        view.put(s);
    }

    static Recall recall(WindowOpened w) {
        return w.main() ? new Recall() : null;
    }

    static Typed typed(View view, TextField.Changed c) {
        return view.typed(c);
    }

    static After after(TextField.Submitted s) {
        return new After(Integer.parseInt(s.field().substring(MAIN.length() + Landmarks.LINE.length())));
    }

    static GoTo goTo(Focused f) {
        return new GoTo(f.line());
    }

    static Step step(Stepped s) {
        return new Step(s.line(), s.by());
    }

    static Nudge nudge(Nudged n) {
        return new Nudge(n.line(), n.by());
    }

    static Place place(Carried c) {
        return new Place(c.line(), c.before());
    }

    static LetGo drop(Dropped d) {
        return new LetGo();
    }

    static Turn turn(View view, Slider.Changed c) {
        view.dragging(c.slider());
        String[] which = c.slider().substring(MAIN.length() + Landmarks.NUMBER.length()).split("\\.");
        return new Turn(Integer.parseInt(which[0]), Integer.parseInt(which[1]), c.value());
    }

    static LetGo letGo(View view, Slider.Committed c) {
        view.dragging("");
        return new LetGo();
    }

    static Make make(Button.Pressed p) {
        return new Make(Making.valueOf(p.button().substring(MAIN.length() + Landmarks.MAKE.length()).toUpperCase(Locale.ROOT)));
    }

    static Object arrange(Button.Pressed p) {
        return switch (p.button().substring(MAIN.length())) {
            case Landmarks.SHEET_NEW -> new New();
            case Landmarks.SHEET_BRING_BACK -> new BringBack();
            case Landmarks.SHEET_ADD -> new Add();
            default -> null;
        };
    }

    static Remove remove(Button.Pressed p) {
        return new Remove(Integer.parseInt(p.button().substring(MAIN.length() + Landmarks.REMOVE.length())));
    }

    static void pressed(View view, Button.Pressed p) {
        view.asked(Command.valueOf(p.button().substring(MAIN.length() + Landmarks.DO.length()).toUpperCase(Locale.ROOT).replace('-', '_')));
    }

    static Object asks(Intent i) {
        return switch (i.command()) {
            case REMOVE -> new Remove(Remove.HERE);
            case UNDO -> new Undo();
            case REDO -> new Redo();
            case NEW -> new New();
            case OPEN -> new OpenFile();
            case SAVE -> new SaveFile(false);
            case SAVE_AS -> new SaveFile(true);
            default -> null;
        };
    }

    static void look(View view, Intent i) {
        if (i.command() != Command.UNDO && i.command() != Command.REDO) {
            view.asked(i.command());
        }
    }
}
