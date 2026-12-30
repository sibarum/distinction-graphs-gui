package sibarum.algcad.core;

import dev.vexelray.framework.core.PickFile;
import dev.vexelray.framework.core.Picked;
import dev.vexelray.runtime.api.Component;
import dev.vexelray.runtime.api.Hears;
import dev.vexelray.runtime.api.Publishes;
import dev.vexelray.runtime.api.Withers;
import sibarum.algcad.core.DraftMessages.Add;
import sibarum.algcad.core.DraftMessages.After;
import sibarum.algcad.core.DraftMessages.BringBack;
import sibarum.algcad.core.DraftMessages.GoTo;
import sibarum.algcad.core.DraftMessages.Keep;
import sibarum.algcad.core.DraftMessages.Kept;
import sibarum.algcad.core.DraftMessages.LetGo;
import sibarum.algcad.core.DraftMessages.Make;
import sibarum.algcad.core.DraftMessages.Measure;
import sibarum.algcad.core.DraftMessages.Measured;
import sibarum.algcad.core.DraftMessages.New;
import sibarum.algcad.core.DraftMessages.Read;
import sibarum.algcad.core.DraftMessages.Recalled;
import sibarum.algcad.core.DraftMessages.Redo;
import sibarum.algcad.core.DraftMessages.Remove;
import sibarum.algcad.core.DraftMessages.Studied;
import sibarum.algcad.core.DraftMessages.Turn;
import sibarum.algcad.core.DraftMessages.Typed;
import sibarum.algcad.core.DraftMessages.Undo;
import sibarum.algcad.core.FileMessages.Fetch;
import sibarum.algcad.core.FileMessages.Fetched;
import sibarum.algcad.core.FileMessages.OpenFile;
import sibarum.algcad.core.FileMessages.SaveFile;
import sibarum.algcad.core.FileMessages.Write;
import sibarum.algcad.core.FileMessages.Written;
import sibarum.algcad.core.MotionMessages.Follow;
import sibarum.algcad.core.MotionMessages.Followed;
import sibarum.algcad.core.MoveMessages.Nudge;
import sibarum.algcad.core.MoveMessages.Place;
import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Motion;
import sibarum.algcad.core.lang.Program;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Track;
import sibarum.algcad.core.lang.Turnable;
import sibarum.atchung.Inbox;
import sibarum.atchung.Ledger;
import sibarum.atchung.Out;
import sibarum.atchung.Step;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The controller. <b>The lines are the drawing</b>: everything the person does changes them, and everything shown is read
 * from them. Every step ends by sending the whole {@link Board}, and by having what changed read ({@link Study}), measured ({@link Measures}),
 * followed ({@link Follows}) and kept.
 *
 * <p>Jobs keep no order, so one reading is out at a time, one measuring, one following and one write; whatever changed meanwhile goes in the next.
 */
@Component
@Hears({Studied.class, Measured.class, Followed.class, Kept.class, Fetched.class, Written.class})
@Publishes({Board.class, Read.class, Measure.class, Follow.class, Keep.class, PickFile.class, Fetch.class, Write.class})
public final class Drafter {

    private static final int CAPACITY = 256;
    /** How far back undo goes. */
    private static final int BACK = 1000;
    /** What the two pickers' answers carry, which nobody else's do. */
    static final long OPENING = 0xA16CAD01L;
    static final long SAVING = 0xA16CAD02L;
    private static final List<PickFile.Filter> TEXT = List.of(new PickFile.Filter("Drawing", List.of("txt")));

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

    /** The lines, which the person is on, and which drawing they are, so that one undone back to is saved in its own file. */
    record Sheet(List<Line> lines, int current, int drawing) {
        Sheet {
            lines = List.copyOf(lines);
        }

        int index() {
            return IntStream.range(0, lines.size()).filter(i -> lines.get(i).id() == current).findFirst().orElse(0);
        }

        Sheet on(int id) {
            return lines.stream().anyMatch(l -> l.id() == id) ? new Sheet(lines, id, drawing) : this;
        }

        Sheet saying(int id, String text) {
            return new Sheet(lines.stream().map(l -> l.id() == id ? new Line(id, text) : l).toList(), current, drawing);
        }

        boolean has(int id) {
            return lines.stream().anyMatch(l -> l.id() == id);
        }

        /** With line {@code id} the {@code to}-th of them, and the person where they were. */
        Sheet moved(int id, int to) {
            List<Line> all = new ArrayList<>(lines);
            all.add(to, all.remove(on(id).index()));
            return new Sheet(all, current, drawing);
        }

        Line line() {
            return lines.get(index());
        }

        boolean blank() {
            return lines.stream().allMatch(l -> l.text().isBlank());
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
     * @param measured the {@code made} of the reading last measured
     * @param measuring whether a measuring is out
     * @param followed what moves, as last sent to be followed, or empty
     * @param following whether a following is out
     * @param track   where that goes
     * @param mosts   what the sliders of the current line end at
     * @param kept    what was last sent to be kept, or null before anything may be
     * @param writing whether a write is out
     * @param previous the drawing the last {@link New} put away, or empty
     * @param keptPrevious that, as last sent to be kept, or null when that failed
     * @param unkept  whether the last write failed, so that the next step tries again
     * @param drawings how many drawings there were
     * @param previousDrawing which of them {@code previous} is, or 0 when it is of another run
     * @param files   the file each was opened from or saved in
     * @param folder  where a file was last chosen, or empty
     * @param picking whether a picker is up
     * @param asking  what is to be saved where the picker says, as it was when that was asked, or empty
     * @param writes  what is to be written in files, the first of which is out
     */
    @Withers
    public record State(Sheet sheet, int last, List<Sheet> past, List<Sheet> next, String run, long era, long steps, long made,
                        long read, long out, long measured, boolean measuring, Reading reading, Extent extent,
                        Optional<Motion> followed, boolean following, Track track, List<Integer> mosts, String kept, boolean writing,
                        String previous, String keptPrevious, boolean unkept, int drawings, int previousDrawing, Map<Integer, String> files,
                        String folder, boolean picking, Optional<Write> asking, List<Write> writes, String message, long heard)
            implements DrafterStateWithers {

        public static final State INITIAL = new State(new Sheet(List.of(new Line(1, "")), 1, 1), 1, List.of(), List.of(), "", 0, 0,
                0, -1, -1, -1, false, Reading.NOTHING, Extent.NOTHING, Optional.empty(), false, Track.NONE, List.of(), null, false, "", "",
                false, 1, 0, Map.of(), "", false, Optional.empty(), List.of(), "", 0);

        public State {
            past = List.copyOf(past);
            next = List.copyOf(next);
            mosts = List.copyOf(mosts);
            files = Map.copyOf(files);
            writes = List.copyOf(writes);
        }

        /** The file of the drawing the person is on, or empty. */
        String file() {
            return files.getOrDefault(sheet.drawing(), "");
        }

        public Board board() {
            List<Turnable> numbers = Turnable.in(sheet.line().text());
            boolean known = numbers.size() == mosts.size();
            return new Board(sheet.lines(), sheet.current(), IntStream.range(0, numbers.size())
                    .mapToObj(i -> new Board.Number(numbers.get(i), known ? mosts.get(i) : numbers.get(i).most())).toList(),
                    reading, extent, new Board.Undoable(era, steps, past.size(), next.size()), message,
                    sheet.blank() && !previous.isEmpty() ? Board.name(previous.lines()) : null, track, heard);
        }
    }

    private final Ledger<State> ledger;

    public Drafter(Inbox inbox, Ledger.Builder<State> b) {
        Step<State, Studied> studied = b.step("studied", Drafter::studied);
        Step<State, Measured> measured = b.step("measured", Drafter::sized);
        Step<State, Kept> kept = b.step("kept", Drafter::kept);
        Step<State, Followed> followed = b.step("followed", Drafter::followed);
        b.on(DraftMessages.STUDIED_TOPIC, studied).on(DraftMessages.MEASURED_TOPIC, measured).on(DraftMessages.KEPT_TOPIC, kept)
                .on(MotionMessages.FOLLOWED_TOPIC, followed);
        Step<State, Fetched> fetched = b.step("fetched", Drafter::fetched);
        Step<State, Written> written = b.step("written", Drafter::written);
        b.on(FileMessages.FETCHED_TOPIC, fetched).on(FileMessages.WRITTEN_TOPIC, written);
        ledger = b.build(inbox, "drafter", CAPACITY);
    }

    // ------------------------------------------------------------------ how every step ends

    private static State shown(State s, Out out) {
        State now = s;
        if (now.out() < 0 && now.read() != now.made()) {
            out.send(DraftMessages.READ_TOPIC, new Read(now.made(), now.sheet().lines()));
            now = now.withOut(now.made());
        }
        if (!now.measuring() && now.measured() != now.read()) {
            out.send(DraftMessages.MEASURE_TOPIC, new Measure(now.read(), now.reading().program(), now.reading().volumes(),
                    now.reading().motion().isPresent()));
            now = now.withMeasuring(true);
        }
        if (!now.following() && !now.followed().equals(now.reading().motion())) {
            Optional<Motion> motion = now.reading().motion();
            motion.ifPresent(m -> out.send(MotionMessages.FOLLOW_TOPIC, new Follow(m)));
            now = now.withFollowed(motion).withFollowing(motion.isPresent()).withTrack(motion.isPresent() ? now.track() : Track.NONE);
        }
        if (!now.writing() && now.kept() != null && (now.unkept() || !now.kept().equals(now.sheet().text()))) {
            boolean known = now.previous().isEmpty() || now.previous().equals(now.keptPrevious());
            out.send(DraftMessages.KEEP_TOPIC, new Keep(now.sheet().text(), known ? null : now.previous()));
            now = now.withKept(now.sheet().text()).withKeptPrevious(now.previous()).withWriting(true);
        }
        out.send(Board.TOPIC, now.board());
        return now;
    }

    /** While what is drawn cannot be read, as in the middle of typing it, the last picture stays. */
    private static State studied(State s, Studied a, Out out) {
        Reading r = a.reading();
        boolean stays = r.program().isEmpty() && s.reading().program().isPresent()
                && r.notes().values().stream().anyMatch(Reading.Note::alert);
        boolean goes = r.motion().isEmpty() && s.reading().motion().isPresent() && r.kinds().entrySet().stream()
                .anyMatch(e -> e.getValue() == Reading.Kind.PARTICLE && r.notes().containsKey(e.getKey()));
        State now = s.withOut(-1).withRead(a.made());
        // A volume stays as it was until it is measured again.
        Map<Integer, Reading.Note> notes = new HashMap<>(r.notes());
        r.volumes().keySet().stream().filter(s.reading().volumes()::containsKey).filter(s.reading().notes()::containsKey)
                .forEach(line -> notes.putIfAbsent(line, s.reading().notes().get(line)));
        return shown(now.withReading(new Reading(notes, r.kinds(), r.drawn(), stays ? s.reading().program() : r.program(),
                r.volumes(), goes ? s.reading().motion() : r.motion())), out);
    }

    private static State followed(State s, Followed f, Out out) {
        return shown(s.withFollowing(false).withTrack(f.track()), out);
    }

    /** While a number is dragged this is always of an older one, and still the best there is. Of another shape it is of no use. */
    private static State sized(State s, Measured m, Out out) {
        Reading r = s.reading();
        Map<Integer, Reading.Note> notes = new HashMap<>(r.notes());
        m.volumes().forEach((line, note) -> {
            if (same(Optional.ofNullable(r.volumes().get(line)), Optional.of(m.of().volumes().get(line)))) {
                notes.put(line, note);
            }
        });
        State now = s.withMeasuring(false).withMeasured(m.of().made())
                .withReading(new Reading(notes, r.kinds(), r.drawn(), r.program(), r.volumes(), r.motion()));
        return shown(same(r.program(), m.of().program()) ? now.withExtent(m.extent()) : now, out);
    }

    /** Whether these differ in their numbers at most. */
    private static boolean same(Optional<Program> a, Optional<Program> b) {
        return a.map(Program::shape).equals(b.map(Program::shape));
    }

    private static State kept(State s, Kept k, Out out) {
        State now = s.withWriting(false).withUnkept(false);
        if (k.problem().isEmpty()) {
            return shown(s.unkept() ? now.withMessage("") : now, out);
        }
        // What was put away is sent again with the next write, since this one may not have kept it. That is at the next step, and
        // not at once, which would ask a disk that is full without end.
        return shown(now.withMessage(k.problem()).withKeptPrevious(null), out).withUnkept(true);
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
        Sheet sheet = sheet(r.lines() == null ? HOLLOW_BALL : r.lines(), 0, s.drawings());
        // What could not be read is not written over. What was done before this was read is not to be gone back to.
        return shown(measured(s.withSheet(sheet).withLast(sheet.current()).withMade(s.made() + 1).withEra(s.era() + 1)
                .withPast(List.of()).withNext(List.of()).withRun("")
                .withPrevious(r.previous()).withKeptPrevious(r.previous())
                .withKept(r.problem().isEmpty() ? sheet.text() : null).withMessage(r.problem())), out);
    }

    /** The lines of {@code text}, with ids after {@code last}, on the last of them. */
    private static Sheet sheet(String text, int last, int drawing) {
        List<Line> lines = new ArrayList<>();
        for (String line : text.split("\n", -1)) {
            lines.add(new Line(last + lines.size() + 1, line.replace("\r", "")));
        }
        return new Sheet(lines, last + lines.size(), drawing);
    }

    /** Another drawing, with nothing in it. What is put away with nothing written on it is not worth bringing back. */
    public static State begin(State s, New n, Out out) {
        if (s.sheet().blank() && s.sheet().lines().size() == 1 && s.file().isEmpty()) {
            return shown(s, out);
        }
        return shown(another(s, ""), out);
    }

    /** A drawing there was not before, with this one put away. */
    private static State another(State s, String text) {
        State now = s.sheet().blank() ? s : s.withPrevious(s.sheet().text()).withPreviousDrawing(s.sheet().drawing());
        return replaced(now.withDrawings(s.drawings() + 1), text, s.drawings() + 1);
    }

    public static State bringBack(State s, BringBack b, Out out) {
        if (s.previous().isEmpty() || !s.sheet().blank()) {
            return s;
        }
        return shown(s.previousDrawing() > 0 ? replaced(s, s.previous(), s.previousDrawing())
                : replaced(s.withDrawings(s.drawings() + 1), s.previous(), s.drawings() + 1), out);
    }

    /** Every line is another, so none has the id of one that was here: undone, those come back. */
    private static State replaced(State s, String text, int drawing) {
        Sheet sheet = sheet(text, s.last(), drawing);
        return measured(changed(s, sheet, "").withLast(sheet.current()));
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

    /** A line after all of them. */
    public static State add(State s, Add a, Out out) {
        return shown(measured(adding(s.withSheet(s.sheet().on(s.sheet().lines().getLast().id())), "")), out);
    }

    private static State adding(State s, String text) {
        int id = s.last() + 1;
        List<Line> lines = new ArrayList<>(s.sheet().lines());
        lines.add(s.sheet().index() + 1, new Line(id, text));
        return changed(s, new Sheet(lines, id, s.sheet().drawing()), "").withLast(id);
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
        int line = r.line() == Remove.HERE ? here.current() : r.line();
        if (here.lines().stream().noneMatch(l -> l.id() == line)) {
            return s;   // pressed twice, before the first was shown
        }
        if (here.lines().size() == 1) {
            return shown(measured(changed(s, here.saying(line, ""), "")), out);
        }
        List<Line> left = new ArrayList<>(here.lines());
        int i = here.on(line).index();
        left.remove(i);
        int on = line == here.current() ? left.get(Math.max(0, i - 1)).id() : here.current();
        return shown(measured(changed(s, new Sheet(left, on, here.drawing()), "")), out);
    }

    /** A line goes up or down one place, which is a change by itself. */
    public static State nudge(State s, Nudge n, Out out) {
        State now = nudged(s, n);
        return now == s ? s : shown(now, out);
    }

    static State nudged(State s, Nudge n) {
        if (!s.sheet().has(n.line())) {
            return s;
        }
        int to = s.sheet().on(n.line()).index() + n.by();
        return to < 0 || to >= s.sheet().lines().size() ? s : measured(changed(s, s.sheet().moved(n.line(), to).on(n.line()), ""));
    }

    /** A line is dragged past another. Until it is let go of ({@link #letGo}), all of it is one change. The person goes to it
     * only then: the sliders of the line they are on would close, and the lines move away from under the pointer. */
    public static State place(State s, Place p, Out out) {
        State now = placed(s, p);
        return now == s ? s : shown(now, out);
    }

    static State placed(State s, Place p) {
        Sheet here = s.sheet();
        if (!here.has(p.line()) || p.before() != Place.LAST && !here.has(p.before())) {
            return s;
        }
        int from = here.on(p.line()).index();
        int before = p.before() == Place.LAST ? here.lines().size() : here.on(p.before()).index();
        int to = before > from ? before - 1 : before;   // counted without the line itself
        return p.before() == p.line() || to == from ? s
                : measured(changed(s, here.moved(p.line(), to), "move " + p.line()));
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

    /** The next turn of the same number, or drag of the same line, is another change. */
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
        // To the line that changes, and not to wherever the person went before undoing it.
        List<Line> changes = will.lines().stream().filter(l -> !s.sheet().lines().contains(l)).toList();
        Sheet there = changes.size() == 1 ? will.on(changes.getFirst().id()) : will;
        return shown(measured(s.withSheet(there).withPast(past).withNext(next).withMade(s.made() + 1).withRun("")), out);
    }

    // ------------------------------------------------------------------ files

    public static State open(State s, OpenFile o, Out out) {
        if (s.picking()) {
            return s;
        }
        out.send(PickFile.TOPIC, PickFile.open(OPENING, s.folder(), TEXT));
        return s.withPicking(true);
    }

    /** What is saved is what there is now, whatever is done while the picker is up. */
    public static State save(State s, SaveFile a, Out out) {
        Write write = new Write(s.sheet().drawing(), s.file(), s.sheet().text());
        if (!a.as() && !s.file().isEmpty()) {
            return writing(s, write, out);
        }
        if (s.picking()) {
            return s;
        }
        String called = Board.name(s.sheet().lines().stream().map(Line::text)).replaceAll("[^\\p{L}\\p{N} _-]+", " ").strip();
        out.send(PickFile.TOPIC, PickFile.save(SAVING, s.folder(),
                s.file().isEmpty() ? (called.isEmpty() ? "untitled" : called) + ".txt" : name(s.file()), TEXT));
        return s.withPicking(true).withAsking(Optional.of(write));
    }

    /** Jobs keep no order, so that two writes of one file could end with the older: one is out at a time. */
    private static State writing(State s, Write w, Out out) {
        if (s.writes().isEmpty()) {
            out.send(FileMessages.WRITE_TOPIC, w);
        }
        List<Write> writes = new ArrayList<>(s.writes());
        writes.add(w);
        return s.withWrites(writes);
    }

    public static State picked(State s, Picked p, Out out) {
        if (p.id() != OPENING && p.id() != SAVING) {
            return s;   // the framework asks for files too
        }
        Optional<Write> asking = s.asking();
        State now = s.withPicking(false).withAsking(Optional.empty());
        if (p.isCancelled()) {
            return now;
        }
        now = now.withFolder(p.path().substring(0, p.path().length() - name(p.path()).length()));
        if (p.id() == OPENING) {
            out.send(FileMessages.FETCH_TOPIC, new Fetch(p.path()));
            return now;
        }
        return asking.isEmpty() ? now : writing(now, new Write(asking.get().drawing(), p.path(), asking.get().lines()), out);
    }

    private static State fetched(State s, Fetched f, Out out) {
        if (!f.problem().isEmpty()) {
            return shown(s.withMessage(f.problem()), out);
        }
        State now = another(s, f.lines());
        return shown(now.withFiles(with(now.files(), now.sheet().drawing(), f.path())).withMessage("Opened " + name(f.path())), out);
    }

    private static State written(State s, Written w, Out out) {
        List<Write> left = s.writes().subList(1, s.writes().size());
        if (!left.isEmpty()) {
            out.send(FileMessages.WRITE_TOPIC, left.getFirst());
        }
        State now = s.withWrites(left);
        return shown(w.problem().isEmpty()
                ? now.withFiles(with(s.files(), w.drawing(), w.path())).withMessage("Saved " + name(w.path()))
                : now.withMessage(w.problem()), out);
    }

    private static Map<Integer, String> with(Map<Integer, String> files, int drawing, String path) {
        Map<Integer, String> all = new HashMap<>(files);
        all.put(drawing, path);
        return all;
    }

    /** The last part of a path. */
    private static String name(String path) {
        return path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1);
    }
}
