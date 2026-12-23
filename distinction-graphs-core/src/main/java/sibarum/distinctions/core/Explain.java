package sibarum.distinctions.core;

import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Finding;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Move;
import sibarum.distinctions.core.graph.Op;
import sibarum.distinctions.core.graph.Solution;
import sibarum.distinctions.core.graph.Value;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** What is picked, in words: how its value was reached, a line for each move, from what was given on down. */
public final class Explain {

    private Explain() {
    }

    /** What the pick is called, or empty when nothing is picked. */
    public static String title(Board b) {
        return b.picked().isPlace() ? b.graph().place(b.picked().id()).label()
                : b.picked().isDistinction() ? sides(b, b.graph().distinction(b.picked().id())) : "";
    }

    /** How the pick stands, in a sentence or two. */
    public static String standing(Board b) {
        if (b.joining().isPresent()) {
            return b.joining().get().how().prompt();
        }
        if (b.picked().isDistinction()) {
            int d = b.picked().id();
            return b.clashesAt(d) ? clash(b, d)
                    : b.solution().beyond().contains(d) ? "Needs more than one root to settle, which is beyond this reading."
                    : b.solution().choices().contains(d) ? loopAt(b, d) ? "A loop comes round here, and two values fit it. Which one is yours to say."
                    : "Opened. Both ways round hold, so which side is which is yours to say."
                    : b.solution().forced().contains(d) ? "Opened. Only this way round fits the rest of the graph."
                    : "Which way it is read follows from which places are known.";
        }
        if (!b.picked().isPlace()) {
            return "Pick a place or a distinction to see where it comes from.";
        }
        int p = b.picked().id();
        String approximate = b.solution().value(p).map(v -> v.approximate()).orElse("");
        String about = approximate.isEmpty() ? "" : " About " + approximate + ".";
        List<Solution.Clash> clashes = b.solution().clashes().stream()
                .filter(c -> b.graph().distinction(c.distinction()).closing(c.op()).orElse(-1) == p).toList();
        if (!clashes.isEmpty()) {
            return clash(b, clashes.get(0).distinction());
        }
        return switch (b.standing(p)) {
            case GIVEN -> "You specified this." + about;
            case COMPUTED -> "Computed, and it could be nothing else." + about;
            case EITHER -> "Computed, up to an exchange of sides." + about;
            case OPEN -> "Open: no single move reaches this. The graph as a whole may still settle it, or rule it out.";
        };
    }

    private static String clash(Board b, int distinction) {
        Solution.Clash c = b.solution().clashes().stream().filter(x -> x.distinction() == distinction).findFirst()
                .orElseThrow();
        String pair = sides(b, b.graph().distinction(distinction));
        if (c.wanted().isEmpty()) {
            Solution.Loop l = b.solution().loops().stream().filter(x -> x.distinction() == distinction && !x.fits())
                    .findFirst().orElseThrow();
            return "No value fits the loop that comes round at " + pair + l.off().map(off -> ": whatever "
                    + b.graph().place(l.place()).label() + " is, it is off by " + off + " each time.").orElse(".");
        }
        Value wanted = c.wanted().get();
        return c.got().map(got -> pair + " closes to " + got + " by " + c.op().sign() + ", not " + wanted + ".")
                .orElse("With a side at 0, " + pair + " closes to 0 by " + c.op().sign() + ", never " + wanted + ".");
    }

    /** One line for each move behind the pick, in the order they were made. */
    public static List<String> steps(Board b) {
        if (b.picked().isDistinction()) {
            Distinction d = b.graph().distinction(b.picked().id());
            List<String> out = new ArrayList<>();
            out.add("Sides: " + side(b, d.a()) + " and " + side(b, d.b()));
            for (Op op : Op.values()) {
                d.closing(op).ifPresent(p -> out.add("Closes to " + side(b, p) + " by " + op.sign()));
            }
            return out;
        }
        return b.behind().stream().filter(b.solution().found()::containsKey)
                .sorted(Comparator.comparingInt((Integer p) -> b.solution().found().get(p).round())
                        .thenComparing(Comparator.naturalOrder()))
                .map(p -> step(b, p)).collect(Collectors.toCollection(ArrayList::new));
    }

    private static String side(Board b, int place) {
        return b.graph().place(place).label() + " = " + b.value(place);
    }

    private static String step(Board b, int place) {
        Graph g = b.graph();
        Finding f = b.solution().found().get(place);
        String is = g.place(place).label() + " = " + f.value();
        if (f.move() == Move.GIVEN) {
            return is + "  (given)";
        }
        Distinction d = g.distinction(f.distinction());
        String by = b.solution().loop(place).map(l -> "going round: " + code(l, g.place(place).label()))
                .orElseGet(() -> f.move() == Move.OPEN ? opened(g, d)
                        : f.move() == Move.LOOP ? "it comes to this whatever is still open" : reading(g, f, d));
        return is + "  (" + by + ")";
    }

    private static boolean loopAt(Board b, int distinction) {
        return b.solution().loops().stream().anyMatch(l -> l.distinction() == distinction);
    }

    /** What a loop asks of the place it was followed from, written out. */
    private static String code(Solution.Loop l, String x) {
        StringBuilder out = new StringBuilder();
        List<String> of = List.of("·" + x + "²", "·" + x, "");
        // The code is written the way it was followed; turned, if need be, so that it begins with a plus.
        boolean turn = l.code().stream().filter(v -> !v.isZero()).findFirst().filter(v -> v.toString().startsWith("-")).isPresent();
        for (int i = 0; i < 3; i++) {
            Value many = turn ? l.code().get(i).negated() : l.code().get(i);
            if (!many.isZero()) {
                String n = many.toString();
                boolean minus = n.startsWith("-") && !n.contains(" ");
                String size = minus ? n.substring(1) : n.contains(" ") ? "(" + n + ")" : n;
                out.append(out.isEmpty() ? minus ? "-" : "" : minus ? " - " : " + ")
                        .append(size.equals("1") && i < 2 ? of.get(i).substring(1) : size + of.get(i));
            }
        }
        return out + " = 0";
    }

    private static String reading(Graph g, Finding f, Distinction d) {
        Op op = f.op().orElseThrow();
        List<String> from = f.from().stream().map(p -> g.place(p).label()).toList();
        if (f.move() == Move.CLOSE) {
            if (from.size() == 1) {
                return "closing: " + from.get(0) + " is 0, whatever the other side is";
            }
            return "closing: " + from.get(0) + " " + op.sign() + " " + from.get(1);
        }
        return "completing: " + from.get(0) + (d.equalSides() ? " ÷ 2" : (op == Op.PLUS ? " - " : " ÷ ") + from.get(1));
    }

    private static String opened(Graph g, Distinction d) {
        String product = g.place(d.product().orElseThrow()).label();
        return d.equalSides() ? "opening " + product + " into equal sides"
                : "opening " + g.place(d.sum().orElseThrow()).label() + " and " + product;
    }

    private static String sides(Board b, Distinction d) {
        return "{" + b.graph().place(d.a()).label() + ", " + b.graph().place(d.b()).label() + "}";
    }
}
