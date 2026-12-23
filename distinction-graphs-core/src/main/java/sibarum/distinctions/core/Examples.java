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
