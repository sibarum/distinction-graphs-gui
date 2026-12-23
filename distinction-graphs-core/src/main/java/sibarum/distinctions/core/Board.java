package sibarum.distinctions.core;

import dev.vexelray.runtime.api.TopicKind;
import sibarum.atchung.Topic;
import sibarum.distinctions.core.graph.Build;
import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Finding;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Move;
import sibarum.distinctions.core.graph.Op;
import sibarum.distinctions.core.graph.Solution;
import sibarum.distinctions.core.graph.Solver;
import sibarum.distinctions.core.graph.Value;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * What the view shows: a graph, how it reads, and what is picked. The questions a view asks of these are answered here,
 * where a test needs no window.
 *
 * @param sheet   the graph open, with its name
 * @param message the last thing said about what the person did, or empty
 * @param alert   whether {@code message} is a refusal
 * @param pointed the distinction {@code message} is about, when it is a refusal because of one
 * @param joining what is half done to two places, waiting on the other
 * @param own     the person's own graphs, by key, in the order they were made
 * @param undo    what there is to undo and redo
 */
public record Board(Sheet sheet, Solution solution, Picked picked, String message, boolean alert, OptionalInt pointed,
                    Optional<Joining> joining, List<Own> own, Undoable undo) {

    /** Everything, every time, so only the newest matters. */
    @TopicKind(TopicKind.Kind.STATE)
    public static final Topic<Board> TOPIC = Topic.state(Board.class);

    /** One of the person's own graphs, in the list of them. */
    public record Own(String key, String name) {
    }

    /**
     * What there is to undo, for the window's own history to keep in step with: Ctrl+Z is the window's, and a field being
     * typed in has it first.
     *
     * @param era  changes when the past is forgotten, as another graph is opened
     * @param made how many changes were ever made, undoing aside
     * @param past how many can be undone now
     * @param next how many can be redone
     */
    public record Undoable(long era, long made, int past, int next) {
    }

    public Board {
        own = List.copyOf(own);
    }

    public String key() {
        return sheet.key();
    }

    public String name() {
        return sheet.name();
    }

    public String about() {
        return sheet.about();
    }

    public Graph graph() {
        return sheet.graph();
    }

    /** Whether this is a graph just begun: the one place, picked, and nothing done to it. */
    public boolean beginning() {
        return sheet.mine() && picked.isPlace() && joining.isEmpty() && graph().places().size() == 1
                && graph().distinctions().isEmpty() && graph().places().stream().noneMatch(p -> p.placed() || p.given().isPresent());
    }

    /** Whether there is anything loose to clear away. */
    public boolean loose() {
        return !Build.withoutLoose(graph(), solution.found().keySet()).equals(graph());
    }

    /** Whether the picked place was joined, or is one that several distinctions, or one twice, have in common. */
    public boolean parts() {
        return picked.isPlace()
                && (Build.uses(graph(), picked.id()) > 1 || !graph().place(picked.id()).joined().isEmpty());
    }

    /** How a place stands: where its value comes from, and whether it is settled. */
    public enum Standing {
        /** The person specified it. */
        GIVEN("given"),
        /** The graph says it, and it could be nothing else. */
        COMPUTED("computed"),
        /** The graph says it, and it changes when a pair is exchanged. */
        EITHER("either way"),
        /** No move reaches it. Several distinctions together may still settle it, or leave nothing it could be. */
        OPEN("open");

        private final String word;

        Standing(String word) {
            this.word = word;
        }

        public String word() {
            return word;
        }
    }

    /** What a wire joins a distinction to: a side, or one of what it closes to. */
    public enum Leg { SIDE, PLUS, TIMES }

    /** Which way a value went along a wire. */
    public enum Way {
        /** From the distinction to the place: the place was computed here. */
        OUT,
        /** From the place to the distinction: something was computed here from it. */
        IN,
        /** Neither. */
        STILL
    }

    /** One wire. A place named twice by a distinction has two. */
    public record Wire(int distinction, int place, Leg leg, Way way) {
    }

    public Standing standing(int place) {
        Finding f = solution.found().get(place);
        return f == null ? Standing.OPEN : f.move() == Move.GIVEN ? Standing.GIVEN
                : solution.varying().contains(place) ? Standing.EITHER : Standing.COMPUTED;
    }

    /** Whether something said about {@code place} does not hold. */
    public boolean clashes(int place) {
        return solution.clashes().stream()
                .anyMatch(c -> graph().distinction(c.distinction()).closing(c.op()).orElse(-1) == place);
    }

    public boolean clashesAt(int distinction) {
        return solution.clashes().stream().anyMatch(c -> c.distinction() == distinction);
    }

    /** Every wire, a distinction's sides first. */
    public List<Wire> wires() {
        List<Wire> out = new ArrayList<>();
        for (Distinction d : graph().distinctions()) {
            out.add(wire(d, d.a(), Leg.SIDE));
            out.add(wire(d, d.b(), Leg.SIDE));
            d.sum().ifPresent(p -> out.add(wire(d, p, Leg.PLUS)));
            d.product().ifPresent(p -> out.add(wire(d, p, Leg.TIMES)));
        }
        return out;
    }

    private Wire wire(Distinction d, int place, Leg leg) {
        Finding f = solution.found().get(place);
        if (f != null && f.distinction() == d.id() && came(f, leg)) {
            return new Wire(d.id(), place, leg, Way.OUT);
        }
        boolean used = solution.found().values().stream().anyMatch(g -> g.distinction() == d.id()
                && g.from().contains(place) && went(g, leg));
        return new Wire(d.id(), place, leg, used ? Way.IN : Way.STILL);
    }

    /** Whether {@code f}, found at its distinction, came out by {@code leg}: a closing by its own, a side by a side. */
    private static boolean came(Finding f, Leg leg) {
        return f.move() == Move.CLOSE ? leg == by(f.op().orElseThrow()) : leg == Leg.SIDE;
    }

    /** Whether {@code f}'s reading went in by {@code leg}. */
    private static boolean went(Finding f, Leg leg) {
        return leg == Leg.SIDE ? f.move() != Move.OPEN
                : f.move() != Move.CLOSE && f.op().map(op -> leg == by(op)).orElse(true);
    }

    private static Leg by(Op op) {
        return op == Op.PLUS ? Leg.PLUS : Leg.TIMES;
    }

    /**
     * The places the pick is about: what is behind it, or, for a place that rests on nothing (given, or open), what it
     * is connected to. Empty when nothing is picked.
     */
    public Set<Integer> litPlaces() {
        Set<Integer> out = new HashSet<>(behind());
        around().forEach(d -> out.addAll(graph().distinction(d).places()));
        return out;
    }

    /** The distinctions that name the picked place, when it rests on nothing; empty otherwise. */
    private Set<Integer> around() {
        Set<Integer> out = new HashSet<>();
        if (picked.isPlace() && behind().size() == 1) {
            graph().distinctions().stream().filter(d -> d.places().contains(picked.id())).forEach(d -> out.add(d.id()));
        }
        return out;
    }

    /**
     * Whether what the pick is not about is faded. Not while the other of two places is being picked, since every place
     * is one it could be, nor for a place connected to nothing, which would fade all there is.
     */
    public boolean fades() {
        return joining.isEmpty() && (picked.isDistinction() || picked.isPlace() && !litDistinctions().isEmpty());
    }

    /**
     * What is behind the pick: a place and all it rests on, or a distinction's own; empty when nothing is picked.
     * A place whose value does not hold is about what says so too, which it does not rest on.
     */
    public Set<Integer> behind() {
        if (picked.isPlace()) {
            Set<Integer> out = new HashSet<>(solution.restsOn(picked.id()));
            out.add(picked.id());
            for (int d : against()) {
                for (int side : List.of(graph().distinction(d).a(), graph().distinction(d).b())) {
                    out.add(side);
                    out.addAll(solution.restsOn(side));
                }
            }
            return out;
        }
        return picked.isDistinction() ? graph().distinction(picked.id()).places() : Set.of();
    }

    /** The distinctions whose sides do not close to the picked place's value. */
    private Set<Integer> against() {
        Set<Integer> out = new HashSet<>();
        for (Solution.Clash c : solution.clashes()) {
            if (picked.isPlace() && graph().distinction(c.distinction()).closing(c.op()).orElse(-1) == picked.id()) {
                out.add(c.distinction());
            }
        }
        return out;
    }

    /** The distinctions the pick is about: every one a value was read through on the way to it. */
    public Set<Integer> litDistinctions() {
        Set<Integer> out = against();
        out.addAll(around());
        if (picked.isDistinction()) {
            out.add(picked.id());
        } else {
            for (int place : behind()) {
                Finding f = solution.found().get(place);
                if (f != null && f.distinction() >= 0) {
                    out.add(f.distinction());
                }
            }
        }
        return out;
    }

    /** Whether the pick is about {@code w}: always for a picked distinction's own or one around it, else only where a value went. */
    public boolean lit(Wire w) {
        return litDistinctions().contains(w.distinction()) && (picked.isDistinction() || against().contains(w.distinction())
                || around().contains(w.distinction())
                || w.way() != Way.STILL && litPlaces().contains(w.place()));
    }

    /** The opened pair the pick is about, whose sides can be exchanged; empty when there is none. */
    public OptionalInt exchangeable() {
        return choice(picked, behind());
    }

    /**
     * What each place whose value is one of two would be if the opened pair {@code what} is about were exchanged, as it is
     * written: only those that would change. Empty when it is about none.
     */
    public Map<Integer, String> otherWay(Picked what) {
        Set<Integer> behind = new HashSet<>();
        if (what.isPlace()) {
            behind.addAll(solution.restsOn(what.id()));
            behind.add(what.id());
        }
        OptionalInt pair = choice(what, behind);
        Map<Integer, String> out = new HashMap<>();
        if (pair.isPresent()) {
            Set<Integer> turned = new HashSet<>(sheet.exchanged());
            if (!turned.remove(pair.getAsInt())) {
                turned.add(pair.getAsInt());
            }
            Solution other = Solver.solve(graph(), turned);
            solution.varying().forEach(p -> other.value(p).map(Value::toString).filter(v -> !v.equals(value(p)))
                    .ifPresent(v -> out.put(p, v)));
        }
        return out;
    }

    /** The opened pair with a choice of sides that {@code what}, with {@code behind} it, is about. */
    private OptionalInt choice(Picked what, Set<Integer> behind) {
        int d = -1;
        if (what.isDistinction()) {
            d = what.id();
        } else if (what.isPlace()) {
            // The nearest one: this place's own, else the deepest of those it rests on.
            d = behind.stream().map(p -> solution.found().get(p))
                    .filter(f -> f != null && f.move() == Move.OPEN && solution.choices().contains(f.distinction()))
                    .max(Comparator.comparingInt(Finding::round)).map(Finding::distinction).orElse(-1);
        }
        return solution.choices().contains(d) ? OptionalInt.of(d) : OptionalInt.empty();
    }

    /** The value at {@code place} as it is written, {@code ?} when it is open. */
    public String value(int place) {
        return solution.value(place).map(Value::toString).orElse("?");
    }

    /** Everything about the graph in one line. */
    public String summary() {
        int[] n = new int[Standing.values().length];
        graph().places().forEach(p -> n[standing(p.id()).ordinal()]++);
        List<String> parts = new ArrayList<>();
        for (Standing s : Standing.values()) {
            if (n[s.ordinal()] > 0) {
                parts.add(n[s.ordinal()] + " " + s.word());
            }
        }
        int clashes = solution.clashes().size();
        if (clashes > 0) {
            parts.add(clashes + (clashes == 1 ? " closing does not hold" : " closings do not hold"));
        }
        return parts.isEmpty() ? "Nothing here yet" : String.join(", ", parts);
    }
}
