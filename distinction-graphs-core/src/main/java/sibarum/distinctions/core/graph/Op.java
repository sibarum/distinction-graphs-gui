package sibarum.distinctions.core.graph;

import java.util.Optional;

/**
 * The two ways a pair closes. Neither is privileged in the bare graph ({@code Graph.lean}); this reading calls one
 * {@code +} and the other {@code ×}.
 */
public enum Op {
    /** What {@code split} opens. Nothing, to it, is void. */
    PLUS("+", Value.ZERO) {
        @Override
        public Optional<Value> join(Value x, Value y) {
            return x.plus(y);
        }

        @Override
        Optional<Value> complete(Value closing, Value side) {
            return closing.minus(side);
        }
    },
    /** What {@code polarize} opens. Nothing, to it, is unit. */
    TIMES("×", Value.ONE) {
        @Override
        public Optional<Value> join(Value x, Value y) {
            return x.times(y);
        }

        @Override
        Optional<Value> complete(Value closing, Value side) {
            return side.isZero() ? Optional.empty() : closing.over(side);
        }
    };

    private final String sign;
    private final Value neutral;

    Op(String sign, Value neutral) {
        this.sign = sign;
        this.neutral = neutral;
    }

    public String sign() {
        return sign;
    }

    public Value neutral() {
        return neutral;
    }

    /** What the pair {@code {x, y}} closes to; empty when it is beyond this reading. */
    public abstract Optional<Value> join(Value x, Value y);

    /** The other side of a pair with this closing; empty when beyond this reading, or when 0 leaves it open. */
    abstract Optional<Value> complete(Value closing, Value side);
}
