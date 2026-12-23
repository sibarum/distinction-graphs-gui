package sibarum.distinctions.core;

import dev.vexelray.runtime.api.Component;
import dev.vexelray.runtime.api.Gives;
import dev.vexelray.runtime.api.Hears;
import dev.vexelray.runtime.api.Publishes;
import dev.vexelray.runtime.api.Withers;
import dev.vexelray.runtime.core.Answer;
import dev.vexelray.runtime.core.Ask;
import sibarum.atchung.Chain;
import sibarum.atchung.Inbox;
import sibarum.atchung.Ledger;
import sibarum.atchung.Out;
import sibarum.atchung.Step;
import sibarum.distinctions.core.BoardMessages.At;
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
import sibarum.distinctions.core.KeepMessages.Keep;
import sibarum.distinctions.core.KeepMessages.Kept;
import sibarum.distinctions.core.KeepMessages.Recalled;
import sibarum.distinctions.core.graph.Build;
import sibarum.distinctions.core.graph.Build.Built;
import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Place;
import sibarum.distinctions.core.graph.Solver;
import sibarum.distinctions.core.graph.Value;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * The controller: which graph is open, what the person did to it, and what is picked, as declared steps on one state.
 *
 * <p>Every step ends by sending the whole {@link Board}, on a state topic: the view needs only the newest, and one flow
 * shows it, whatever caused it. What the graph says is worked out from the state each time and never kept in it, so the
 * state cannot disagree with it.
 *
 * <h2>Examples, and the person's own</h2>
 *
 * <p>An example can be given values, exchanged and moved about, and is as it was when it is next opened. The first change
 * to what is <em>in</em> it makes a copy that is the person's own, and that is kept: written as it changes, with nothing
 * to save. Every change can be undone while the graph stays open.
 *
 * <p>The public steps are what {@code -gui}'s {@code ExplorerFlows} runs here ({@code Flow.step(State.class,
 * Explorer::open)}). It hears two messages itself: a write that is done, and the person's answer to its question.
 */
@Component
@Hears({Kept.class, Answer.class})
@Publishes({Board.class, Keep.class, Ask.class})
public final class Explorer {

    private static final int CAPACITY = 256;
    /** How far back undo goes. */
    private static final int BACK = 1000;
    private static final int NAME = 60;

    /**
     * Everything the explorer knows.
     *
     * @param sheet   the graph open, as the person has it
     * @param own     every graph of theirs, the open one included, in the order they were made
     * @param last    the highest number one of theirs was ever keyed with
     * @param past    what {@code sheet} was before each change, the newest last
     * @param next    what undoing took away, the first to redo last
     * @param era     how many times the past was forgotten
     * @param made    how many changes were made
     * @param message what the last step has to say, or empty
     * @param alert   whether that is a refusal
     * @param pointed the distinction it is refused because of, if one
     * @param keeping what is kept, and what is still to be
     * @param asking  the question the person is being asked
     */
    @Withers
    public record State(Sheet sheet, List<Sheet> own, int last, List<Sheet> past, List<Sheet> next, long era, long made,
                        Picked picked, Optional<Joining> joining, String message, boolean alert, OptionalInt pointed, Keeping keeping,
                        Optional<Asking> asking) implements ExplorerStateWithers {

        public static final State INITIAL = new State(Examples.ALL.get(0).sheet(), List.of(), 0, List.of(), List.of(), 0, 0,
                Picked.NOTHING, Optional.empty(), "", false, OptionalInt.empty(), Keeping.NOTHING, Optional.empty());

        public State {
            own = List.copyOf(own);
            past = List.copyOf(past);
            next = List.copyOf(next);
        }

        Graph graph() {
            return sheet.graph();
        }

        State saying(String what) {
            return withMessage(what).withAlert(false).withPointed(OptionalInt.empty());
        }

        State refusing(String what) {
            return withMessage(what).withAlert(true).withPointed(OptionalInt.empty());
        }

        /** This with {@code s} open and nothing done to it yet. */
        State opened(Sheet s) {
            return withSheet(s).withPast(List.of()).withNext(List.of()).withEra(era + 1).withPicked(Picked.NOTHING)
                    .withJoining(Optional.empty()).saying("");
        }

        /** This with {@code s} in place of the graph open, in the list too when it is the person's own. */
        State holding(Sheet s) {
            return s.mine() ? withSheet(s).withOwn(own.stream().map(o -> o.key().equals(s.key()) ? s : o).toList())
                    .withKeeping(keeping.changing(s.key())) : withSheet(s);
        }

        /** This with one more of the person's own, open. */
        State adding(Sheet s) {
            Sheet mine = s.keyed(Sheet.MINE + (last + 1));
            List<Sheet> all = new ArrayList<>(own);
            all.add(mine);
            return withOwn(all).withLast(last + 1).withKeeping(keeping.changing(mine.key())).opened(mine);
        }

        /** What is picked, or nothing once that has gone. */
        State pickingWhatIsHere() {
            boolean here = picked.isPlace() ? graph().places().stream().anyMatch(p -> p.id() == picked.id())
                    : graph().distinctions().stream().anyMatch(d -> d.id() == picked.id());
            return here ? this : withPicked(Picked.NOTHING);
        }

        /** What the view shows of this. */
        public Board board() {
            return new Board(sheet, Solver.solve(graph(), sheet.exchanged()), picked, message, alert, pointed, joining,
                    own.stream().map(s -> new Board.Own(s.key(), s.name())).toList(),
                    new Board.Undoable(era, made, past.size(), next.size()));
        }
    }

    /**
     * What is kept between runs, and what is still to be. Jobs keep no order, so one write is out at a time, and whatever
     * changed meanwhile goes in the next.
     *
     * @param open    what the last write remembered as open
     * @param writing whether one is out
     */
    record Keeping(String open, Set<String> changed, Set<String> removed, boolean writing) {

        static final Keeping NOTHING = new Keeping("", Set.of(), Set.of(), false);

        Keeping {
            changed = Set.copyOf(changed);
            removed = Set.copyOf(removed);
        }

        Keeping changing(String key) {
            return new Keeping(open, plus(changed, Set.of(key)), removed, writing);
        }

        Keeping removing(String key) {
            Set<String> left = new HashSet<>(changed);
            left.remove(key);
            return new Keeping(open, left, plus(removed, Set.of(key)), writing);
        }

        private static Set<String> plus(Set<String> a, Set<String> b) {
            Set<String> out = new HashSet<>(a);
            out.addAll(b);
            return out;
        }
    }

    /** A question out: whether to lose the graph {@code key}, and the run that waits on the answer. */
    record Asking(long id, String key, Chain.Resume run) {
    }

    private final Ledger<State> ledger;

    public Explorer(Inbox inbox, Ledger.Builder<State> b) {
        Step<State, Kept> kept = b.step("kept", Explorer::kept);
        Step<State, Answer> answered = b.step("answered", Explorer::answered);
        b.on(KeepMessages.KEPT_TOPIC, kept).on(Answer.TOPIC, answered);
        ledger = b.build(inbox, "explorer", CAPACITY);
    }

    // ------------------------------------------------------------------ how every step ends

    private static State shown(State s, Out out) {
        State kept = keep(s, out);
        out.send(Board.TOPIC, kept.board());
        return kept;
    }

    /** Send what is still to be kept, unless a write is out already: its reply sends the rest. */
    private static State keep(State s, Out out) {
        Keeping k = s.keeping();
        if (k.writing() || k.changed().isEmpty() && k.removed().isEmpty() && k.open().equals(s.sheet().key())) {
            return s;
        }
        out.send(KeepMessages.KEEP_TOPIC, new Keep(s.sheet().key(),
                s.own().stream().filter(o -> k.changed().contains(o.key())).toList(), k.removed()));
        return s.withKeeping(new Keeping(s.sheet().key(), Set.of(), Set.of(), true));
    }

    /** A write is done. What it could not write is tried again with the next change, not at once and for ever. */
    private static State kept(State s, Kept done, Out out) {
        Keeping k = s.keeping();
        State next = s.withKeeping(new Keeping(k.open(), k.changed(), k.removed(), false));
        if (done.problem().isEmpty()) {
            return keep(next, out);
        }
        Set<String> again = Keeping.plus(k.changed(), done.failed());
        again.removeIf(key -> s.own().stream().noneMatch(o -> o.key().equals(key)));
        State failed = next.withKeeping(new Keeping(k.open(), again, k.removed(), false)).refusing(done.problem());
        out.send(Board.TOPIC, failed.board());
        return failed;
    }

    /** The graph open is now {@code next}, which can be undone. */
    private static State changed(State s, Sheet next) {
        List<Sheet> past = new ArrayList<>(s.past());
        past.add(s.sheet());
        return s.withPast(past.size() > BACK ? past.subList(1, past.size()) : past).withNext(List.of())
                .withMade(s.made() + 1).holding(next).withJoining(Optional.empty());
    }

    private static State changed(State s, Graph next) {
        return changed(s, s.sheet().withGraph(next));
    }

    /** {@code s} ready for a change to what is in the graph: an example becomes the person's own first. */
    private static State mine(State s) {
        if (s.sheet().mine()) {
            return s;
        }
        // What the example says of itself need not be true of what it becomes.
        Sheet copy = new Sheet("", unused(s, s.sheet().name()), "Began as " + s.sheet().name() + ".", s.graph(),
                s.sheet().exchanged());
        return s.adding(copy).withPicked(s.picked()).withJoining(s.joining());
    }

    /** {@code name}, or {@code name 2} and on, whichever nothing here is called. */
    private static String unused(State s, String name) {
        Set<String> used = new HashSet<>();
        Examples.ALL.forEach(e -> used.add(e.name()));
        s.own().forEach(o -> used.add(o.name()));
        String free = name;
        for (int i = 2; used.contains(free); i++) {
            free = name + " " + i;
        }
        return free;
    }

    // ------------------------------------------------------------------ opening and picking

    /** What was kept is here: show what was open last, or the first example. */
    public static State recalled(State s, Recalled r, Out out) {
        State next = s.withOwn(r.sheets()).withLast(r.last())
                .withKeeping(new Keeping(r.open(), Set.of(), Set.of(), false));
        next = next.opened(find(next, r.open()));
        return shown(r.unread().isEmpty() ? next
                : next.refusing("Could not read " + String.join(", ", r.unread()) + ". Left as it was."), out);
    }

    public static State open(State s, Open open, Out out) {
        return shown(s.opened(find(s, open.key())), out);
    }

    private static Sheet find(State s, String key) {
        return s.own().stream().filter(o -> o.key().equals(key)).findFirst().orElseGet(() -> Examples.of(key).sheet());
    }

    /** Pick something; with something half done to two places, a place is the other, and anything else stops it. */
    public static State pick(State s, Pick pick, Out out) {
        if (s.joining().isEmpty()) {
            return shown(s.withPicked(pick.what()).pickingWhatIsHere().saying(""), out);
        }
        Joining j = s.joining().get();
        if (!pick.what().isPlace()) {
            return shown(s.withJoining(Optional.empty()).saying("Stopped."), out);
        }
        int other = pick.what().id();
        if (j.how() == Joining.How.JOIN) {
            Optional<String> apart = Build.apart(s.graph(), j.place(), other);
            if (apart.isPresent()) {
                return shown(s.refusing(apart.get()), out);
            }
            String was = label(s, other);
            State m = mine(s);
            Built b = Build.join(m.graph(), j.place(), other);
            return shown(changed(m, b.graph()).withPicked(Picked.place(b.id()))
                    .saying(was + " and " + label(m, j.place()) + " are one place now."), out);
        }
        State m = mine(s);
        Built b = Build.close(m.graph(), j.place(), other);
        return shown(changed(m, b.graph()).withPicked(Picked.distinction(b.id()))
                .saying("Closed " + label(m, j.place()) + " and " + label(m, other) + "."), out);
    }

    private static String label(State s, int place) {
        return s.graph().place(place).label();
    }

    // ------------------------------------------------------------------ values

    /** Give the picked place a value. What does not read as one changes nothing and says so. */
    public static State give(State s, Give give, Out out) {
        if (!s.picked().isPlace()) {
            return shown(s.refusing("Pick a place first, then give it a value."), out);
        }
        if (give.text().isBlank()) {
            return letGo(s, new LetGo(), out);
        }
        Optional<Value> value = Value.parse(give.text());
        if (value.isEmpty()) {
            return shown(s.refusing("“" + give.text().strip() + "” is not a value here. Try 3, -2/3, 0.5, i or √2."), out);
        }
        int id = s.picked().id();
        String gave = "Gave " + label(s, id) + " the value " + value.get() + ".";
        if (s.graph().place(id).given().equals(value)) {
            return shown(s.saying(gave), out);
        }
        return shown(changed(s, s.graph().with(id, p -> p.giving(value))).saying(gave), out);
    }

    public static State letGo(State s, LetGo go, Out out) {
        if (!s.picked().isPlace() || s.graph().place(s.picked().id()).given().isEmpty()) {
            return shown(s.refusing("Nothing was given here to let go."), out);
        }
        int id = s.picked().id();
        return shown(changed(s, s.graph().with(id, p -> p.giving(Optional.empty())))
                .saying("Let " + label(s, id) + " go."), out);
    }

    public static State exchange(State s, Exchange exchange, Out out) {
        OptionalInt d = s.board().exchangeable();
        if (d.isEmpty()) {
            return shown(s.refusing("There is no opened pair here with sides to exchange."), out);
        }
        Set<Integer> next = new HashSet<>(s.sheet().exchanged());
        if (!next.remove(d.getAsInt())) {
            next.add(d.getAsInt());
        }
        return shown(changed(s, s.sheet().withExchanged(next)).saying("Exchanged the two sides."), out);
    }

    // ------------------------------------------------------------------ what is in the graph

    public static State newGraph(State s, NewGraph asked, Out out) {
        Built b = Build.place(new Graph(List.of(), List.of()));
        return shown(s.adding(new Sheet("", unused(s, "My graph"), "", b.graph(), Set.of()))
                .withPicked(Picked.place(b.id())).saying("Open this place, close it with another, or give it a value."), out);
    }

    public static State addPlace(State s, AddPlace add, Out out) {
        State m = mine(s);
        Built b = Build.place(m.graph());
        return shown(changed(m, b.graph()).withPicked(Picked.place(b.id()))
                .saying("Added " + b.graph().place(b.id()).label() + "."), out);
    }

    /**
     * The place opened stays picked, so asking twice does not open what the first made. A place is opened once by each
     * operation: another pair that closes to it is made by closing two places and joining.
     */
    public static State openPair(State s, OpenPair open, Out out) {
        if (!s.picked().isPlace()) {
            return shown(s.refusing("Pick the place to open first."), out);
        }
        int id = s.picked().id();
        Optional<Distinction> already = s.graph().distinctions().stream()
                .filter(d -> d.closing(open.op()).orElse(-1) == id).findFirst();
        if (already.isPresent()) {
            return shown(s.refusing(label(s, id) + " is already open by " + open.op().sign() + ", into "
                    + label(s, already.get().a()) + " and " + label(s, already.get().b()) + ".")
                    .withPointed(OptionalInt.of(already.get().id())), out);
        }
        State m = mine(s);
        Built b = Build.open(m.graph(), id, open.op());
        String other = b.graph().place(b.id()).label();
        return shown(changed(m, b.graph()).saying("Opened " + label(s, id) + " by " + open.op().sign() + ". Give "
                + (s.board().standing(id) == Board.Standing.OPEN ? label(s, id) + " and " + other + " values" : other + " a value")
                + " to settle the pair."), out);
    }

    public static State with(State s, With with, Out out) {
        if (!s.picked().isPlace()) {
            return shown(s.refusing("Pick the first of the two places first."), out);
        }
        return shown(s.withJoining(Optional.of(new Joining(with.how(), s.picked().id()))).saying(with.how().prompt()), out);
    }

    public static State part(State s, Part part, Out out) {
        if (!s.board().parts()) {
            return shown(s.refusing("Nothing is shared here to part."), out);
        }
        State m = mine(s);
        int id = s.picked().id();
        Graph g = Build.part(m.graph(), id);
        Place from = m.graph().place(id);
        // A joined place gives back the last it took in, which comes last in the graph.
        String said = from.joined().isEmpty() ? " into " + Build.uses(m.graph(), id) + " places."
                : " and " + g.places().get(g.places().size() - 1).label() + " again.";
        return shown(changed(m, g).saying("Parted " + from.label() + said), out);
    }

    public static State rename(State s, Rename rename, Out out) {
        String name = rename.name().strip();
        if (name.isEmpty() || name.length() > NAME) {
            return shown(s.refusing(name.isEmpty() ? "It needs a name." : "That is too long for a name."), out);
        }
        String was = s.picked().isPlace() ? label(s, s.picked().id()) : s.sheet().name();
        if (name.equals(was)) {
            return shown(s.saying(""), out);
        }
        State m = mine(s);
        Sheet next = s.picked().isPlace() ? m.sheet().withGraph(m.graph().with(s.picked().id(), p -> named(p, name)))
                : m.sheet().named(name);
        return shown(changed(m, next).saying("Called " + was + " " + name + "."), out);
    }

    private static Place named(Place p, String name) {
        return p.called(name);
    }

    /** Take away what is picked. With nothing picked it is the graph, which undo does not bring back, so that is asked. */
    @Gives(Confirmed.class)
    public static State remove(State s, Remove remove, Out out) {
        if (s.picked().isPlace() || s.picked().isDistinction()) {
            State m = mine(s);
            int id = s.picked().id();
            String gone = Explain.title(s.board());
            Graph g = s.picked().isPlace() ? Build.withoutPlace(m.graph(), id) : Build.withoutDistinction(m.graph(), id);
            return shown(changed(m, g).withPicked(Picked.NOTHING).saying("Removed " + gone + "."), out);
        }
        if (!s.sheet().mine()) {
            return shown(s.refusing("Pick what to remove. The examples stay."), out);
        }
        if (s.asking().isPresent()) {
            return s;
        }
        out.send(Ask.TOPIC, new Ask(out.run(), "Remove this graph?", s.sheet().name() + " and its file will be gone for good.",
                List.of("Remove", "Cancel"), Explorer.class));
        return s.withAsking(Optional.of(new Asking(out.run(), s.sheet().key(), out.holdForPerson())));
    }

    /** What says nothing yet and was never named goes, as one change. */
    public static State clearLoose(State s, ClearLoose clear, Out out) {
        if (!s.board().loose()) {
            return shown(s.refusing("There are no loose ends here."), out);
        }
        State m = mine(s);
        Graph g = Build.withoutLoose(m.graph(), s.board().solution().found().keySet());
        int gone = m.graph().places().size() - g.places().size();
        return shown(changed(m, g).pickingWhatIsHere()
                .saying("Cleared " + gone + (gone == 1 ? " loose place." : " loose places.")), out);
    }

    private static State answered(State s, Answer a, Out out) {
        if (s.asking().isEmpty() || s.asking().get().id() != a.id()) {
            return s;
        }
        if (a.button() == 0) {
            out.resume(s.asking().get().run(), new Confirmed());
            return s;
        }
        return s.withAsking(Optional.empty());
    }

    /** They said yes: the graph asked about goes, and the first example is shown if it was open. */
    public static State removeGraph(State s, Confirmed yes, Out out) {
        if (s.asking().isEmpty()) {
            return s;
        }
        String key = s.asking().get().key();
        State next = s.withAsking(Optional.empty()).withKeeping(s.keeping().removing(key))
                .withOwn(s.own().stream().filter(o -> !o.key().equals(key)).toList());
        String name = find(s, key).name();
        return shown((s.sheet().key().equals(key) ? next.opened(Examples.ALL.get(0).sheet()) : next)
                .saying("Removed " + name + "."), out);
    }

    // ------------------------------------------------------------------ back and forth

    public static State undo(State s, Undo undo, Out out) {
        if (s.past().isEmpty()) {
            return shown(s.refusing("Nothing to undo."), out);
        }
        List<Sheet> next = new ArrayList<>(s.next());
        next.add(s.sheet());
        return shown(s.withPast(s.past().subList(0, s.past().size() - 1)).withNext(next).withJoining(Optional.empty())
                .holding(s.past().get(s.past().size() - 1)).pickingWhatIsHere().saying("Undone."), out);
    }

    public static State redo(State s, Redo redo, Out out) {
        if (s.next().isEmpty()) {
            return shown(s.refusing("Nothing to redo."), out);
        }
        List<Sheet> past = new ArrayList<>(s.past());
        past.add(s.sheet());
        return shown(s.withNext(s.next().subList(0, s.next().size() - 1)).withPast(past).withJoining(Optional.empty())
                .holding(s.next().get(s.next().size() - 1)).pickingWhatIsHere().saying("Redone."), out);
    }

    // ------------------------------------------------------------------ where things are

    /** A place was put down, and stays where the person put it. One that has gone meanwhile, another graph being open, is nothing. */
    public static State moved(State s, Moved m, Out out) {
        if (s.graph().places().stream().noneMatch(p -> p.id() == m.place())) {
            return s;
        }
        Optional<Joining> half = s.joining();
        return shown(changed(s, s.graph().with(m.place(), p -> p.at(m.at().x(), m.at().y()).placed(true))).withJoining(half), out);
    }

    /** What {@link Arrange} is asked, as it is now. */
    @Gives(Layout.class)
    public static State tidy(State s, Tidy tidy, Out out) {
        out.result(new Layout(s.sheet().key(), s.graph()));
        return s;
    }

    /** {@link Arrange}'s answer, unless another graph was opened while it worked. What was placed by hand no longer is. */
    public static State laidOut(State s, LaidOut l, Out out) {
        if (!l.key().equals(s.sheet().key())) {
            return s;
        }
        Graph g = s.graph();
        for (var e : l.places().entrySet()) {
            At at = e.getValue();
            g = g.with(e.getKey(), p -> p.at(at.x(), at.y()).placed(false));
        }
        return shown(changed(s, g).saying("Laid out afresh."), out);
    }
}
