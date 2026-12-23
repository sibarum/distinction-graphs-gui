package sibarum.distinctions.core;

import dev.vexelray.runtime.api.Component;
import dev.vexelray.runtime.api.Gives;
import dev.vexelray.runtime.api.Hears;
import dev.vexelray.runtime.api.Publishes;
import dev.vexelray.runtime.api.Withers;
import dev.vexelray.framework.core.WindowOpened;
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
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Solver;
import sibarum.distinctions.core.graph.Value;

import java.util.HashSet;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * The controller: which graph is open, what the person gave it, and what is picked, as declared steps on one state.
 *
 * <p>Every step ends by sending the whole {@link Board}, on a state topic: the view needs only the newest, and one flow
 * shows it, whatever caused it. What the graph says is worked out from the state each time and never kept in it, so the
 * state cannot disagree with it.
 *
 * <p>The public steps are what {@code -gui}'s {@code ExplorerFlows} runs here ({@code Flow.step(State.class,
 * Explorer::open)}). It hears one message itself, the window opening, which starts the first example.
 */
@Component
@Hears(WindowOpened.class)
@Publishes(Board.class)
public final class Explorer {

    private static final int CAPACITY = 256;

    /**
     * Everything the explorer knows.
     *
     * @param example   the key of the example open
     * @param graph     the graph as the person has it: the example's, with what they gave, let go and moved
     * @param exchanged the opened pairs the person wants the other way round, by distinction
     * @param message   what the last step has to say, or empty
     * @param alert     whether that is a refusal
     */
    @Withers
    public record State(String example, Graph graph, Set<Integer> exchanged, Picked picked, String message, boolean alert)
            implements ExplorerStateWithers {

        public static final State INITIAL = of(Examples.ALL.get(0));

        public State {
            exchanged = Set.copyOf(exchanged);
        }

        static State of(Examples.Example e) {
            return new State(e.key(), e.graph(), Set.of(), Picked.NOTHING, "", false);
        }

        State saying(String what) {
            return withMessage(what).withAlert(false);
        }

        State refusing(String what) {
            return withMessage(what).withAlert(true);
        }

        /** What the view shows of this. */
        public Board board() {
            Examples.Example e = Examples.of(example);
            return new Board(example, e.name(), e.about(), graph, Solver.solve(graph, exchanged), picked, message, alert);
        }
    }

    private final Ledger<State> ledger;

    public Explorer(Inbox inbox, Ledger.Builder<State> b) {
        Step<State, WindowOpened> begin = b.step("begin", Explorer::begin);
        b.on(WindowOpened.TOPIC, begin);
        ledger = b.build(inbox, "explorer", CAPACITY);
    }

    private static State begin(State s, WindowOpened opened, Out out) {
        return opened.main() ? shown(s, out) : s;
    }

    private static State shown(State s, Out out) {
        out.send(Board.TOPIC, s.board());
        return s;
    }

    // ------------------------------------------------------------------ what a flow runs here

    public static State open(State s, Open open, Out out) {
        return shown(State.of(Examples.of(open.example())), out);
    }

    public static State pick(State s, Pick pick, Out out) {
        return shown(s.withPicked(pick.what()).saying(""), out);
    }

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
        return shown(s.withGraph(s.graph().with(id, p -> p.giving(value)))
                .saying("Gave " + s.graph().place(id).label() + " the value " + value.get() + "."), out);
    }

    public static State letGo(State s, LetGo go, Out out) {
        if (!s.picked().isPlace() || s.graph().place(s.picked().id()).given().isEmpty()) {
            return shown(s.refusing("Nothing was given here to let go."), out);
        }
        int id = s.picked().id();
        return shown(s.withGraph(s.graph().with(id, p -> p.giving(Optional.empty())))
                .saying("Let " + s.graph().place(id).label() + " go."), out);
    }

    public static State exchange(State s, Exchange exchange, Out out) {
        OptionalInt d = s.board().exchangeable();
        if (d.isEmpty()) {
            return shown(s.refusing("There is no opened pair here with sides to exchange."), out);
        }
        Set<Integer> next = new HashSet<>(s.exchanged());
        if (!next.remove(d.getAsInt())) {
            next.add(d.getAsInt());
        }
        return shown(s.withExchanged(next).saying("Exchanged the two sides."), out);
    }

    /** A place was put down. One that has gone meanwhile, another example being open, is nothing. */
    public static State moved(State s, Moved m, Out out) {
        if (s.graph().places().stream().noneMatch(p -> p.id() == m.place())) {
            return s;
        }
        return shown(s.withGraph(s.graph().with(m.place(), p -> p.at(m.at().x(), m.at().y()))), out);
    }

    /** What {@link Arrange} is asked, as it is now. */
    @Gives(Layout.class)
    public static State tidy(State s, Tidy tidy, Out out) {
        out.result(new Layout(s.example(), s.graph()));
        return s;
    }

    /** {@link Arrange}'s answer, unless another example was opened while it worked. */
    public static State laidOut(State s, LaidOut l, Out out) {
        if (!l.example().equals(s.example())) {
            return s;
        }
        Graph g = s.graph();
        for (var e : l.places().entrySet()) {
            At at = e.getValue();
            g = g.with(e.getKey(), p -> p.at(at.x(), at.y()));
        }
        return shown(s.withGraph(g).saying("Laid out afresh."), out);
    }
}
