package sibarum.algcad.core;

import dev.vexelray.runtime.api.Component;
import dev.vexelray.runtime.api.Hears;
import dev.vexelray.runtime.api.Publishes;
import dev.vexelray.runtime.api.Withers;
import sibarum.algcad.core.DraftMessages.After;
import sibarum.algcad.core.DraftMessages.GoTo;
import sibarum.algcad.core.DraftMessages.Keep;
import sibarum.algcad.core.DraftMessages.Kept;
import sibarum.algcad.core.DraftMessages.LetGo;
import sibarum.algcad.core.DraftMessages.Make;
import sibarum.algcad.core.DraftMessages.Read;
import sibarum.algcad.core.DraftMessages.Recalled;
import sibarum.algcad.core.DraftMessages.Redo;
import sibarum.algcad.core.DraftMessages.Remove;
import sibarum.algcad.core.DraftMessages.Studied;
import sibarum.algcad.core.DraftMessages.Turn;
import sibarum.algcad.core.DraftMessages.Typed;
import sibarum.algcad.core.DraftMessages.Undo;
import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Turnable;
import sibarum.atchung.Inbox;
import sibarum.atchung.Ledger;
import sibarum.atchung.Out;
import sibarum.atchung.Step;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The controller. <b>The lines are the drawing</b>: everything the person does changes them, and everything shown is read
 * from them. Every step ends by sending the whole {@link Board}, and by having what changed read ({@link Study}) and kept.
 *
 * <p>Jobs keep no order, so one reading is out at a time, and one write; whatever changed meanwhile goes in the next.
 */
@Component
@Hears({Studied.class, Kept.class})
@Publishes({Board.class, Read.class, Keep.class})
public final class Drafter {

    private static final int CAPACITY = 256;
    /** How far back undo goes. */
    private static final int BACK = 1000;

    /** What a first run opens on. */
    static final String HOLLOW_BALL = """
            # hollow ball
            g(x, y, z): sin x cos y + sin y cos z + sin z cos x
            k = 26/5
            a: x² + y² + z² ≤ 1 ∩ -7/25 ≤ g(k x, k y, k z) ≤ 7/25
            r + 3/5 = 1
            b: x² + y² ≤ r²
            s = a ∖ b
            volume(s)""";

    /** The lines, and which the person is on. */
    record Sheet(List<Line> lines, int current) {
        Sheet {
            lines = List.copyOf(lines);
        }

        int index() {
            return IntStream.range(0, lines.size()).filter(i -> lines.get(i).id() == current).findFirst().orElse(0);
        }

        Sheet on(int id) {
            return lines.stream().anyMatch(l -> l.id() == id) ? new Sheet(lines, id) : this;
        }

        Sheet saying(int id, String text) {
            return new Sheet(lines.stream().map(l -> l.id() == id ? new Line(id, text) : l).toList(), current);
        }

        Line line() {
            return lines.get(index());
        }

        String text() {
            return lines.stream().map(Line::text).collect(Collectors.joining("\n"));
        }
    }

    /**
     * Everything the drafter knows.
     *
     * @param last    the highest id a line ever had
     * @param run     what the last change was part of, such as typing on one line: more of it is undone with it
     * @param made    how many changes were made, undoing included, which names what a reading is of
     * @param read    the {@code made} that {@code reading} is of
     * @param out     the {@code made} being read, or -1
     * @param mosts   what the sliders of the current line end at
     * @param kept    what was last sent to be kept, or null before anything may be
     * @param writing whether a write is out
     */
    @Withers
    public record State(Sheet sheet, int last, List<Sheet> past, List<Sheet> next, String run, long era, long steps, long made,
                        long read, long out, Reading reading, Extent extent, List<Integer> mosts, String kept, boolean writing,
                        String message, long heard) implements DrafterStateWithers {

        public static final State INITIAL = new State(new Sheet(List.of(new Line(1, "")), 1), 1, List.of(), List.of(), "", 0, 0,
                0, -1, -1, Reading.NOTHING, Extent.NOTHING, List.of(), null, false, "", 0);

        public State {
            past = List.copyOf(past);
            next = List.copyOf(next);
            mosts = List.copyOf(mosts);
        }

        public Board board() {
            List<Turnable> numbers = Turnable.in(sheet.line().text());
            boolean known = numbers.size() == mosts.size();
            return new Board(sheet.lines(), sheet.current(), IntStream.range(0, numbers.size())
                    .mapToObj(i -> new Board.Number(numbers.get(i), known ? mosts.get(i) : numbers.get(i).most())).toList(),
                    reading, extent, new Board.Undoable(era, steps, past.size(), next.size()), message, heard);
        }
    }

    private final Ledger<State> ledger;

    public Drafter(Inbox inbox, Ledger.Builder<State> b) {
        Step<State, Studied> studied = b.step("studied", Drafter::studied);
        Step<State, Kept> kept = b.step("kept", Drafter::kept);
        b.on(DraftMessages.STUDIED_TOPIC, studied).on(DraftMessages.KEPT_TOPIC, kept);
        ledger = b.build(inbox, "drafter", CAPACITY);
    }

    // ------------------------------------------------------------------ how every step ends

    private static State shown(State s, Out out) {
        State now = s;
        if (now.out() < 0 && now.read() != now.made()) {
            out.send(DraftMessages.READ_TOPIC, new Read(now.made(), now.sheet().lines()));
            now = now.withOut(now.made());
        }
        if (!now.writing() && now.kept() != null && !now.kept().equals(now.sheet().text())) {
            out.send(DraftMessages.KEEP_TOPIC, new Keep(now.sheet().text()));
            now = now.withKept(now.sheet().text()).withWriting(true);
        }
        out.send(Board.TOPIC, now.board());
        return now;
    }

    /** While what is drawn cannot be read, as in the middle of typing it, the last picture stays. */
    private static State studied(State s, Studied a, Out out) {
        Reading r = a.reading();
        boolean stays = r.program().isEmpty() && s.reading().program().isPresent()
                && r.notes().values().stream().anyMatch(Reading.Note::alert);
        State now = s.withOut(-1).withRead(a.made());
        return shown(stays ? now.withReading(new Reading(r.notes(), r.kinds(), List.of(), s.reading().program(), r.volumes()))
                : now.withReading(r).withExtent(a.extent()), out);
    }

    private static State kept(State s, Kept k, Out out) {
        return shown(s.withWriting(false).withMessage(k.problem()), out);
    }

    /** The sheet is now {@code next}. It is undone with the change before when both are part of {@code run}, unless that is empty. */
    private static State changed(State s, Sheet next, String run) {
        State now = s.withSheet(next).withMade(s.made() + 1).withRun(run).withNext(List.of()).withMessage("");
        if (!run.isEmpty() && run.equals(s.run())) {
            return now;
        }
        List<Sheet> past = new ArrayList<>(s.past());
        past.add(s.sheet());
        return now.withPast(past.size() > BACK ? past.subList(1, past.size()) : past).withSteps(s.steps() + 1);
    }

    /** With the sliders of the line the person is on ending where they should for what it says. */
    private static State measured(State s) {
        return s.withMosts(Turnable.in(s.sheet().line().text()).stream().map(Turnable::most).toList());
    }

    // ------------------------------------------------------------------ the steps

    public static State recalled(State s, Recalled r, Out out) {
        List<Line> lines = new ArrayList<>();
        for (String text : (r.lines() == null ? HOLLOW_BALL : r.lines()).split("\n", -1)) {
            lines.add(new Line(lines.size() + 1, text.replace("\r", "")));
        }
        Sheet sheet = new Sheet(lines, lines.size());
        // What could not be read is not written over.
        return shown(measured(s.withSheet(sheet).withLast(lines.size()).withMade(s.made() + 1).withEra(s.era() + 1)
                .withKept(r.problem().isEmpty() ? sheet.text() : null).withMessage(r.problem())), out);
    }

    public static State typed(State s, Typed t, Out out) {
        State now = s.withHeard(t.count());
        boolean other = s.sheet().lines().stream().anyMatch(l -> l.id() == t.line() && !l.text().equals(t.text()));
        return !other ? shown(now, out)
                : shown(measured(changed(now, s.sheet().saying(t.line(), t.text()).on(t.line()), "type " + t.line())), out);
    }

    /** Enter: a line after this one. */
    public static State after(State s, After a, Out out) {
        return shown(measured(adding(s.withSheet(s.sheet().on(a.line())), "")), out);
    }

    private static State adding(State s, String text) {
        int id = s.last() + 1;
        List<Line> lines = new ArrayList<>(s.sheet().lines());
        lines.add(s.sheet().index() + 1, new Line(id, text));
        return changed(s, new Sheet(lines, id), "").withLast(id);
    }

    public static State goTo(State s, GoTo g, Out out) {
        return g.line() == s.sheet().current() ? s : shown(measured(s.withSheet(s.sheet().on(g.line())).withRun("")), out);
    }

    public static State step(State s, DraftMessages.Step g, Out out) {
        Sheet here = s.sheet().on(g.line());
        int to = Math.clamp(here.index() + g.by(), 0, here.lines().size() - 1);
        return shown(measured(s.withSheet(here.on(here.lines().get(to).id())).withRun("")), out);
    }

    public static State remove(State s, Remove r, Out out) {
        Sheet here = s.sheet();
        if (here.lines().size() == 1) {
            return shown(measured(changed(s, here.saying(here.current(), ""), "")), out);
        }
        List<Line> left = new ArrayList<>(here.lines());
        int i = here.index();
        left.remove(i);
        return shown(measured(changed(s, new Sheet(left, left.get(Math.max(0, i - 1)).id()), "")), out);
    }

    /** A button: its line is written after the one the person is on, or in its place when that is empty. */
    public static State make(State s, Make m, Out out) {
        List<String> drawn = s.reading().drawn().stream().filter(n -> !n.startsWith("#")).toList();
        if (drawn.size() < m.what().takes) {
            return shown(s.withMessage(m.what().label + (m.what().takes == 1 ? " needs a shape." : " needs two shapes that are drawn.")), out);
        }
        String a = drawn.isEmpty() ? "" : drawn.getLast();
        for (String name : drawn) {
            if (m.what().takes == 1 && s.sheet().line().text().matches(name + "\\s*[:=].*")) {
                a = name;
            }
        }
        String text = m.what().line(s.sheet().lines(), a, drawn.size() < 2 ? "" : drawn.get(drawn.size() - 2));
        boolean blank = s.sheet().line().text().isBlank();
        return shown(measured(blank ? changed(s, s.sheet().saying(s.sheet().current(), text), "") : adding(s, text)), out);
    }

    /** A number is turned: the line says the new one. */
    public static State turn(State s, Turn t, Out out) {
        Sheet here = s.sheet();
        List<Turnable> numbers = Turnable.in(here.line().text());
        if (here.current() != t.line() || t.which() >= numbers.size() || numbers.size() != s.mosts().size()) {
            return s;
        }
        String text = numbers.get(t.which()).turned(here.line().text(), s.mosts().get(t.which()), t.part());
        return text.equals(here.line().text()) ? s
                : shown(changed(s, here.saying(t.line(), text), "turn " + t.line() + " " + t.which()), out);
    }

    /** The next turn of the same number is another change. */
    public static State letGo(State s, LetGo l, Out out) {
        return s.withRun("");
    }

    public static State undo(State s, Undo u, Out out) {
        if (s.past().isEmpty()) {
            return s;
        }
        List<Sheet> past = new ArrayList<>(s.past());
        List<Sheet> next = new ArrayList<>(s.next());
        next.add(s.sheet());
        Sheet was = past.removeLast();
        return shown(measured(s.withSheet(was).withPast(past).withNext(next).withMade(s.made() + 1).withRun("")), out);
    }

    public static State redo(State s, Redo r, Out out) {
        if (s.next().isEmpty()) {
            return s;
        }
        List<Sheet> past = new ArrayList<>(s.past());
        List<Sheet> next = new ArrayList<>(s.next());
        past.add(s.sheet());
        Sheet will = next.removeLast();
        return shown(measured(s.withSheet(will).withPast(past).withNext(next).withMade(s.made() + 1).withRun("")), out);
    }
}
