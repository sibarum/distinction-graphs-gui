package sibarum.distinctions.core;

import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Place;
import sibarum.distinctions.core.graph.Value;

import java.util.List;
import java.util.Optional;

/** Graphs worth looking at first. Each shows one thing {@code cott-lean}'s {@code Distinctions} says about them. */
public final class Examples {

    /**
     * @param key stable: a control's address ends in it
     */
    public record Example(String key, String name, String about, Graph graph) {

        Sheet sheet() {
            return new Sheet(key, name, about, graph, java.util.Set.of());
        }
    }

    /** In the order they are best met. */
    public static final List<Example> ALL = List.of(
            new Example("foundation", "Foundation",
                    "Void and unit are given. The pair that cancels by + and by × at once is i and -i.",
                    new Graph(List.of(open(0, "one side", .2f, .28f), open(1, "other side", .2f, .72f),
                            given(2, "void", "0", .8f, .28f), given(3, "unit", "1", .8f, .72f)),
                            List.of(Distinction.both(0, 0, 1, 2, 3)))),
            new Example("closing", "Closing a pair",
                    "Both sides are given, so both closings follow. Let a side go and give a closing: the same"
                            + " distinction is read the other way.",
                    new Graph(List.of(given(0, "a", "3", .2f, .28f), given(1, "b", "4", .2f, .72f),
                            open(2, "sum", .8f, .28f), open(3, "product", .8f, .72f)),
                            List.of(Distinction.both(0, 0, 1, 2, 3)))),
            new Example("completing", "Below void",
                    "5 and something close to 3 by +. Completing the pair is subtraction, and it leaves the numbers"
                            + " it started from.",
                    new Graph(List.of(given(0, "a", "5", .2f, .28f), open(1, "what is missing", .2f, .72f),
                            given(2, "sum", "3", .8f, .28f), open(3, "product", .8f, .72f)),
                            List.of(Distinction.both(0, 0, 1, 2, 3)))),
            new Example("counting", "Counting",
                    "One unit, shared by every distinction. Give the last place instead of the unit and the count"
                            + " runs backwards.",
                    new Graph(List.of(given(0, "unit", "1", .5f, .82f), open(1, "two", .2f, .22f),
                            open(2, "three", .5f, .22f), open(3, "four", .8f, .22f)),
                            List.of(Distinction.plus(0, 0, 0, 1), Distinction.plus(1, 1, 0, 2),
                                    Distinction.plus(2, 2, 0, 3)))),
            new Example("logarithm", "Logarithm",
                    "One shape, run with × from a base above and with + from 1 below. 8 stands over 3, its logarithm in"
                            + " base 2. Change the base: only the top row changes.",
                    new Graph(List.of(given(0, "base", "2", .14f, .34f), open(1, "squared", .5f, .14f),
                            open(2, "cubed", .86f, .34f), given(3, "unit", "1", .14f, .66f),
                            open(4, "two", .5f, .86f), open(5, "three", .86f, .66f)),
                            List.of(Distinction.times(0, 0, 0, 1), Distinction.times(1, 1, 0, 2),
                                    Distinction.plus(2, 3, 3, 4), Distinction.plus(3, 4, 3, 5)))),
            new Example("golden", "Golden pair",
                    "Opening 1 and -1. What each side is depends on which is which; that they add to 1 does not.",
                    new Graph(List.of(open(0, "one side", .5f, .28f), open(1, "other side", .5f, .72f),
                            given(2, "sum", "1", .14f, .28f), given(3, "product", "-1", .14f, .72f),
                            given(4, "unit", "1", .86f, .14f), open(5, "one more", .86f, .58f)),
                            List.of(Distinction.both(0, 0, 1, 2, 3), Distinction.plus(1, 0, 4, 5)))),
            new Example("shared", "A shared side",
                    "Two opened pairs hold a side in common, and only one way round fits both.",
                    new Graph(List.of(open(0, "left", .16f, .5f), open(1, "shared", .5f, .5f), open(2, "right", .84f, .5f),
                            given(3, "sum 1", "3", .33f, .16f), given(4, "product 1", "2", .33f, .84f),
                            given(5, "sum 2", "5", .67f, .16f), given(6, "product 2", "6", .67f, .84f)),
                            List.of(Distinction.both(0, 0, 1, 3, 4), Distinction.both(1, 1, 2, 5, 6)))),
            new Example("root", "Equal sides",
                    "One place is both sides. Closing to 2 by × it is a root of 2, and its sign is left open.",
                    new Graph(List.of(open(0, "side", .2f, .5f), open(1, "sum", .8f, .28f), given(2, "product", "2", .8f, .72f)),
                            List.of(Distinction.both(0, 0, 0, 1, 2)))),
            new Example("turn", "A full turn",
                    "Void and unit open into i. One more is an eighth of a turn, and each square turns twice as far."
                            + " 16 faces the way 1 does, and is not 1: it went round once.",
                    new Graph(List.of(open(0, "one side", .38f, .2f), open(1, "other side", .38f, .8f),
                            given(2, "void", "0", .12f, .2f), given(3, "unit", "1", .12f, .8f),
                            open(4, "eighth", .64f, .5f), open(5, "quarter", .64f, .14f),
                            open(6, "half", .88f, .5f), open(7, "full", .88f, .86f)),
                            List.of(Distinction.both(0, 0, 1, 2, 3), Distinction.plus(1, 0, 3, 4),
                                    Distinction.times(2, 4, 4, 5), Distinction.times(3, 5, 5, 6),
                                    Distinction.times(4, 6, 6, 7)))),
            new Example("hexagon", "Hexagon",
                    "Every place is the sum of its two neighbours. Give any two that are side by side, and the ring"
                            + " closes after six.",
                    new Graph(List.of(given(0, "a", "1", .32f, .14f), given(1, "b", "3", .68f, .14f),
                            open(2, "c", .88f, .5f), open(3, "d", .68f, .86f), open(4, "e", .32f, .86f),
                            open(5, "f", .12f, .5f)),
                            List.of(Distinction.plus(0, 5, 1, 0), Distinction.plus(1, 0, 2, 1),
                                    Distinction.plus(2, 1, 3, 2), Distinction.plus(3, 2, 4, 3),
                                    Distinction.plus(4, 3, 5, 4), Distinction.plus(5, 4, 0, 5)))),
            new Example("liar", "The liar",
                    "This sentence is false: it is its own opposite, and they close to 1. One half fits; 0 and 1 do"
                            + " not.",
                    new Graph(List.of(open(0, "it", .5f, .16f), given(1, "true", "1", .16f, .5f),
                            open(2, "opposite", .5f, .84f), given(3, "nothing", "0", .84f, .5f)),
                            List.of(Distinction.plus(0, 0, 2, 1), Distinction.plus(1, 2, 3, 0)))),
            new Example("clash", "Too much given",
                    "2 and 2 do not close to 5. Only the closing that does not hold is marked; the pair beside it is"
                            + " untouched.",
                    new Graph(List.of(given(0, "a", "2", .14f, .28f), given(1, "b", "2", .14f, .72f),
                            given(2, "sum", "5", .5f, .28f), given(3, "c", "7", .86f, .28f), open(4, "product", .5f, .72f)),
                            List.of(Distinction.plus(0, 0, 1, 2), Distinction.times(1, 1, 3, 4)))));

    private Examples() {
    }

    /** The example with this key, or the first. */
    public static Example of(String key) {
        return ALL.stream().filter(e -> e.key().equals(key)).findFirst().orElse(ALL.get(0));
    }

    private static Place open(int id, String label, float x, float y) {
        return new Place(id, label, Optional.empty(), x, y);
    }

    private static Place given(int id, String label, String value, float x, float y) {
        return new Place(id, label, Value.parse(value), x, y);
    }
}
