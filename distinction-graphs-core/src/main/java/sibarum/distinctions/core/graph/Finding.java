package sibarum.distinctions.core.graph;

import java.util.List;
import java.util.Optional;

/**
 * A value at a place, and why.
 *
 * @param distinction the distinction that gave it, or -1 when it was given
 * @param op          which closing it was read by; empty when given, or when opened from both
 * @param from        the places it was read from
 * @param round       how many moves deep it is: 0 when given
 */
public record Finding(Value value, Move move, int distinction, Optional<Op> op, List<Integer> from, int round) {

    public Finding {
        from = List.copyOf(from);
    }

    static Finding given(Value value) {
        return new Finding(value, Move.GIVEN, -1, Optional.empty(), List.of(), 0);
    }
}
