package sibarum.distinctions;

import dev.vexelray.framework.core.WindowOpened;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.runtime.api.Flow;
import dev.vexelray.runtime.api.Flows;
import dev.vexelray.runtime.api.Retrigger;
import sibarum.distinctions.CanvasMessages.Dragged;
import sibarum.distinctions.CanvasMessages.Dropped;
import sibarum.distinctions.CanvasMessages.Hovered;
import sibarum.distinctions.CanvasMessages.Tapped;
import sibarum.distinctions.core.Arrange;
import sibarum.distinctions.core.Board;
import sibarum.distinctions.core.BoardMessages.Exchange;
import sibarum.distinctions.core.BoardMessages.Give;
import sibarum.distinctions.core.BoardMessages.LaidOut;
import sibarum.distinctions.core.BoardMessages.Layout;
import sibarum.distinctions.core.BoardMessages.LetGo;
import sibarum.distinctions.core.BoardMessages.Moved;
import sibarum.distinctions.core.BoardMessages.Open;
import sibarum.distinctions.core.BoardMessages.Pick;
import sibarum.distinctions.core.BoardMessages.Tidy;
import sibarum.distinctions.core.EditMessages.AddPlace;
import sibarum.distinctions.core.EditMessages.ClearLoose;
import sibarum.distinctions.core.EditMessages.Confirmed;
import sibarum.distinctions.core.EditMessages.NewGraph;
import sibarum.distinctions.core.EditMessages.OpenPair;
import sibarum.distinctions.core.EditMessages.Part;
import sibarum.distinctions.core.EditMessages.Redo;
import sibarum.distinctions.core.EditMessages.Remove;
import sibarum.distinctions.core.EditMessages.Rename;
import sibarum.distinctions.core.EditMessages.Undo;
import sibarum.distinctions.core.EditMessages.With;
import sibarum.distinctions.core.Explorer;
import sibarum.distinctions.core.Picked;
import sibarum.distinctions.core.Explorer.State;
import sibarum.distinctions.core.KeepMessages.Recall;
import sibarum.distinctions.core.KeepMessages.Recalled;
import sibarum.distinctions.core.ReadGraphs;
import sibarum.kronometer.anim.Motion;

import java.time.Duration;

import java.util.Map;

/**
 * Everything the person can do here, one method each: what starts it, and each step in the lane it belongs to.
 *
 * <h2>Asking, and showing</h2>
 *
 * <p>Whatever is asked ends at one of the {@link Explorer}'s steps, and every step sends the whole {@link Board}. One
 * flow, {@link #showing}, starts on that and plays the view to it. So asking is {@code MANY}, no press being lost to the
 * next, and showing is {@code RESTART}: a newer board cuts the glide to the one before and sets off from wherever it had
 * got to. The two policies are why these are two flows and not the end of each.
 */
@Flows
final class ExplorerFlows {

    static final String MAIN = "main.";
    static final String EXAMPLES = MAIN + Landmarks.EXAMPLE + "*";
    static final String PLACES = MAIN + Landmarks.PLACE + "*";
    static final String VALUE = MAIN + Landmarks.VALUE;
    static final String CALLED = MAIN + Landmarks.CALLED;
    static final String COMMANDS = MAIN + Landmarks.DO + "*";
    static final String FIRST = MAIN + Landmarks.FIRST + "*";
    static final String FIRST_VALUE = MAIN + Landmarks.FIRST_VALUE;
    static final String UNDO = MAIN + Landmarks.UNDO;
    static final String HISTORY = MAIN + Landmarks.HISTORY + "*";
    static final String TIDY = MAIN + Landmarks.TIDY;
    static final String FOLDS = MAIN + Landmarks.FOLD + "*";

    private ExplorerFlows() {
    }

    /** <b>The board changed</b>, whoever asked: glide to it. */
    static Flow showing() {
        return Flow.on(Board.class)
                .then(Board.class, Flow.play(View.class, ExplorerFlows::show))
                .retrigger(Retrigger.RESTART);
    }

    /** <b>The window opens</b>: what was kept is read, and what was open last is shown. */
    static Flow starting() {
        return Flow.on(WindowOpened.class)
                .then(WindowOpened.class, Flow.decide(ExplorerFlows::recall))
                .then(Recall.class, Flow.work(ReadGraphs.class))
                .then(Recalled.class, Flow.step(State.class, Explorer::recalled))
                .retrigger(Retrigger.IGNORE);
    }

    /** <b>A graph's button</b>, an example's or one of the person's own, opens it. */
    static Flow opening() {
        return Flow.on(Button.Pressed.class, EXAMPLES)
                .then(Button.Pressed.class, Flow.decide(ExplorerFlows::example))
                .then(Open.class, Flow.step(State.class, Explorer::open))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A place, a distinction or the bare canvas is tapped</b>, or Enter pressed on one: it is what is picked. */
    static Flow picking() {
        return Flow.on(Tapped.class)
                .then(Tapped.class, Flow.decide(ExplorerFlows::pick))
                .then(Pick.class, Flow.step(State.class, Explorer::pick))
                .retrigger(Retrigger.MANY);
    }

    /**
     * <b>The pointer is over a value that is one of two</b>, or over the pair it hangs on: it and everything that goes with
     * it shake loose and snap to the other way, and back, until the pointer leaves. Leaving is the same flow, so it cuts
     * what coming over began. The explorer is not told: nothing is changed by looking.
     */
    static Flow glimpsing() {
        return Flow.on(Hovered.class)
                .then(Hovered.class, Flow.read(View.class, ExplorerFlows::hovering))
                .then(Glimpse.class, Flow.decide(ExplorerFlows::otherWay))
                .then(OtherWay.class, Flow.play(View.class, ExplorerFlows::glimpse))
                .retrigger(Retrigger.RESTART);
    }

    /**
     * <b>A place is dragged</b>: one run from the first move to the drop, and it and its wires follow the pointer. Told
     * on the view and nothing else, so it runs in the frame the pointer moved. Another hand's drag has a run of its own.
     */
    static Flow dragging() {
        return Flow.on(Dragged.class, PLACES).keyedByAddress()
                .during(Flow.heardAtTrigger(Dragged.class), Flow.tell(View.class, ExplorerFlows::drag))
                .until(Flow.heardAtTrigger(Dropped.class))
                .within(Duration.ofMinutes(5))
                .retrigger(Retrigger.IGNORE);
    }

    /**
     * <b>A place is dropped</b>: the explorer hears where. Not the end of {@link #dragging}, whose run would then be
     * coordinated on the explorer's lane, every move a frame behind the pointer for the sake of the last.
     */
    static Flow dropping() {
        return Flow.on(Dropped.class, PLACES)
                .then(Dropped.class, Flow.read(View.class, ExplorerFlows::drop))
                .then(Moved.class, Flow.step(State.class, Explorer::moved))
                .retrigger(Retrigger.MANY);
    }

    /** <b>Enter in the value field</b> gives the picked place what is typed. */
    static Flow giving() {
        return Flow.on(TextField.Submitted.class, VALUE)
                .then(TextField.Submitted.class, Flow.decide(ExplorerFlows::give))
                .then(Give.class, Flow.step(State.class, Explorer::give))
                .retrigger(Retrigger.MANY);
    }

    /** <b>Enter in the name field</b> renames the picked place, or the graph. */
    static Flow naming() {
        return Flow.on(TextField.Submitted.class, CALLED)
                .then(TextField.Submitted.class, Flow.decide(ExplorerFlows::rename))
                .then(Rename.class, Flow.step(State.class, Explorer::rename))
                .retrigger(Retrigger.MANY);
    }

    /**
     * <b>A command</b>: its button or its chord, each one of the explorer's steps. Removing a graph is the one that takes
     * two: the first asks the person, and holds the run until they say.
     */
    static Flow commanding() {
        return Flow.on(Button.Pressed.class, COMMANDS).orOn(Intent.class)
                .then(Button.Pressed.class, Flow.decide(ExplorerFlows::pressed))
                .or(Intent.class, Flow.decide(ExplorerFlows::asks))
                .then(Pick.class, Flow.step(State.class, Explorer::pick))
                .or(LetGo.class, Flow.step(State.class, Explorer::letGo))
                .or(Exchange.class, Flow.step(State.class, Explorer::exchange))
                .or(NewGraph.class, Flow.step(State.class, Explorer::newGraph))
                .or(AddPlace.class, Flow.step(State.class, Explorer::addPlace))
                .or(OpenPair.class, Flow.step(State.class, Explorer::openPair))
                .or(With.class, Flow.step(State.class, Explorer::with))
                .or(Part.class, Flow.step(State.class, Explorer::part))
                .or(Undo.class, Flow.step(State.class, Explorer::undo))
                .or(Redo.class, Flow.step(State.class, Explorer::redo))
                .or(ClearLoose.class, Flow.step(State.class, Explorer::clearLoose))
                .or(Remove.class, Flow.step(State.class, Explorer::remove))
                .then(Confirmed.class, Flow.step(State.class, Explorer::removeGraph))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A first move</b>, on the canvas of a graph just begun, opens its one place. */
    static Flow beginning() {
        return Flow.on(Button.Pressed.class, FIRST)
                .then(Button.Pressed.class, Flow.decide(ExplorerFlows::first))
                .then(OpenPair.class, Flow.step(State.class, Explorer::openPair))
                .retrigger(Retrigger.MANY);
    }

    /** <b>The other first move</b>: a value, which is typed where one always is. */
    static Flow valuing() {
        return Flow.on(Button.Pressed.class, FIRST_VALUE)
                .then(Button.Pressed.class, Flow.tell(View.class, ExplorerFlows::toValue))
                .retrigger(Retrigger.MANY);
    }

    /**
     * <b>A side panel's button or its chord</b> folds it, or opens it again. The view's alone. {@code MANY}, as any chord
     * starts a run here: a newer fold takes over from one still moving by itself ({@link Ui#fold}).
     */
    static Flow folding() {
        return Flow.on(Button.Pressed.class, FOLDS).orOn(Intent.class)
                .then(Button.Pressed.class, Flow.decide(ExplorerFlows::folded))
                .or(Intent.class, Flow.decide(ExplorerFlows::folds))
                .then(Fold.class, Flow.play(View.class, ExplorerFlows::fold))
                .retrigger(Retrigger.MANY);
    }

    /** <b>The window came to have room for both panels</b>, or no longer has: made bigger or smaller, or zoomed. */
    static Flow fitting() {
        return Flow.on(Fold.class)
                .then(Fold.class, Flow.play(View.class, ExplorerFlows::fold))
                .retrigger(Retrigger.MANY);
    }

    /**
     * <b>The undo and redo buttons</b> do what Ctrl+Z and Ctrl+Y do, which the window's history hears for itself: what is
     * being typed first, then the graph. The graph's turn comes back as an {@link Intent}.
     */
    static Flow undoing() {
        return Flow.on(Button.Pressed.class, HISTORY)
                .then(Button.Pressed.class, Flow.tell(View.class, ExplorerFlows::back))
                .retrigger(Retrigger.MANY);
    }

    /** <b>Lay it out afresh</b>: the explorer says what there is, a job works out where it goes, the explorer takes it. */
    static Flow tidying() {
        return Flow.on(Button.Pressed.class, TIDY)
                .then(Button.Pressed.class, Flow.decide(ExplorerFlows::tidy))
                .then(Tidy.class, Flow.step(State.class, Explorer::tidy))
                .then(Layout.class, Flow.work(Arrange.class))
                .then(LaidOut.class, Flow.step(State.class, Explorer::laidOut))
                .retrigger(Retrigger.IGNORE);
    }

    /** <b>Zoom</b>: the view's alone, so it is in the frame of the key. */
    static Flow zooming() {
        return Flow.on(Intent.class)
                .then(Intent.class, Flow.tell(View.class, ExplorerFlows::zoom))
                .retrigger(Retrigger.MANY);
    }

    // ------------------------------------------------------------------ the steps

    static Motion show(View view, Board board) {
        return view.show(board);
    }

    /** What the pointer is over ({@link Picked#NOTHING} when it left), on the board it is over it on. */
    record Glimpse(Board board, Picked what) {
    }

    /** What each place would be the other way, on that board. */
    record OtherWay(Board board, Map<Integer, String> values) {
    }

    static Glimpse hovering(View view, Hovered h) {
        return view.board() == null ? null : new Glimpse(view.board(), h.over() ? h.what() : Picked.NOTHING);
    }

    static OtherWay otherWay(Glimpse g) {
        return new OtherWay(g.board(), g.board().otherWay(g.what()));
    }

    static Motion glimpse(View view, OtherWay o) {
        return view.glimpse(o.board(), o.values());
    }

    static void drag(View view, Dragged d) {
        view.drag(d.place(), d.at());
    }

    static Moved drop(View view, Dropped d) {
        return view.drop(d.place(), d.at());
    }

    static void zoom(View view, Intent i) {
        view.zoom(i.command().zoom);
    }

    static Open example(Button.Pressed p) {
        return new Open(p.button().substring(MAIN.length() + Landmarks.EXAMPLE.length()));
    }

    static Pick pick(Tapped t) {
        return new Pick(t.what());
    }

    static Give give(TextField.Submitted s) {
        return new Give(s.text());
    }

    static Recall recall(WindowOpened w) {
        return w.main() ? new Recall() : null;
    }

    static Rename rename(TextField.Submitted s) {
        return new Rename(s.text());
    }

    static void back(View view, Button.Pressed p) {
        view.back(p.button().equals(UNDO));
    }

    static Object pressed(Button.Pressed p) {
        return Intent.Command.of(p.button().substring(MAIN.length())).asks;
    }

    static OpenPair first(Button.Pressed p) {
        return (OpenPair) Intent.Command.of(Landmarks.DO + p.button().substring(MAIN.length() + Landmarks.FIRST.length())).asks;
    }

    static void toValue(View view, Button.Pressed p) {
        view.toValue();
    }

    static Fold folded(Button.Pressed p) {
        return p.button().endsWith(Landmarks.FOLD_LEFT) ? Fold.LEFT : Fold.RIGHT;
    }

    static Fold folds(Intent i) {
        return i.command() == Intent.Command.FOLD_LEFT ? Fold.LEFT : i.command() == Intent.Command.FOLD_RIGHT ? Fold.RIGHT : null;
    }

    static Motion fold(View view, Fold f) {
        return view.fold(f);
    }

    static Object asks(Intent i) {
        return i.command().asks;
    }

    static Tidy tidy(Button.Pressed p) {
        return new Tidy();
    }
}
