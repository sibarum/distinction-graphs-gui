package sibarum.distinctions.core.graph;

/** How a place came by its value: specified, or by one of the three moves of {@code Core.lean}. */
public enum Move {
    /** The person specified it. */
    GIVEN,
    /** Both sides are known, so the closing is. */
    CLOSE,
    /** A closing and one side are known, so the other side is. */
    COMPLETE,
    /** Both closings are known, so the pair is, but not which side is which. */
    OPEN
}
