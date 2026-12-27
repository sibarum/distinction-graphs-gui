package sibarum.distinctions.core.world;

import sibarum.distinctions.core.graph.Value;

/**
 * The character of {@link Axes}, in two parts.
 *
 * @param life  a direction, which rests at 0: every node takes some of it, and with none left it is over
 * @param phase the product of every landing in order, which rests at 1 and is never 0: its time. Only which way it points
 *              means anything, and its sign; how long it is counts the turns
 */
public record Being(Quaternion life, Quaternion phase) {

    public Being {
        if (phase.isZero()) {
            throw new IllegalArgumentException("a phase is never 0");
        }
    }

    /** One with no history yet. */
    public static Being fresh(Quaternion life) {
        return new Being(life, Quaternion.ONE);
    }

    /**
     * How alike two histories are, by their phases: 1 when they are the same but for the sign, and 1/4 by chance.
     * Whatever is landed on after, by both, leaves this as it is.
     */
    public Value alike(Being o) {
        Value dot = phase.dot(o.phase);
        return dot.times(dot).orElseThrow().over(phase.square().times(o.phase.square()).orElseThrow()).orElseThrow();
    }
}
