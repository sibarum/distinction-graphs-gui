package sibarum.distinctions.core;

import sibarum.distinctions.core.graph.Op;

/**
 * What the person asks of a graph itself: to add to it, take from it, name it, undo. Each arrives as a flow's step
 * ({@code -gui}'s {@code ExplorerFlows}), so none has a topic.
 */
public final class EditMessages {

    /** Start a graph of the person's own, with one place in it. */
    public record NewGraph() {
    }

    public record AddPlace() {
    }

    /** Open the picked place into a pair that closes to it by {@code op}. */
    public record OpenPair(Op op) {
    }

    /** The next place picked goes with the picked one, as {@code how} says. */
    public record With(Joining.How how) {
    }

    /** Give every use of the picked place a place of its own. */
    public record Part() {
    }

    /** Take away what is picked, or, with nothing picked, the graph. */
    public record Remove() {
    }

    /** Take away everything that says nothing yet and was never named. */
    public record ClearLoose() {
    }

    /** Call the picked place this, or, with no place picked, the graph. */
    public record Rename(String name) {
    }

    public record Undo() {
    }

    public record Redo() {
    }

    /** The person said yes to losing a graph. */
    public record Confirmed() {
    }

    private EditMessages() {
    }
}
