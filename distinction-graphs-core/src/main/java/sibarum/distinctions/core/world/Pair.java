package sibarum.distinctions.core.world;

import sibarum.distinctions.core.graph.Value;

/**
 * A distinction between quaternions, by its sides, with what they close to. Which side is which is what neither closing
 * says, and here that is an order: the sides of a {@link #mixed} pair are the one meeting taken both ways round.
 */
public record Pair(Quaternion a, Quaternion b) {

    private static final Value HALF = Value.of(1, 2);

    /** {@code {ab, ba}}: what two things make of each other, in either order. */
    public static Pair mixed(Quaternion a, Quaternion b) {
        return new Pair(a.times(b), b.times(a));
    }

    /** The closing by +. Of a mixed pair, the anti-commutator: the same whichever came first. */
    public Quaternion sum() {
        return a.plus(b);
    }

    /** The closing by ×. */
    public Quaternion product() {
        return a.times(b);
    }

    /** What the closings leave open. Of a mixed pair, the commutator, which turns its sign with the order. */
    public Quaternion difference() {
        return a.minus(b);
    }

    /** Half of {@link #sum}, so that with {@link #halfDifference} it makes {@code a}. */
    public Quaternion halfSum() {
        return sum().times(HALF);
    }

    public Quaternion halfDifference() {
        return difference().times(HALF);
    }
}
