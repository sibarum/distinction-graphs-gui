package sibarum.distinctions.core.world;

import sibarum.distinctions.core.graph.Value;

/**
 * {@code w + xi + yj + zk}, each part a fraction. A direction in space is one with no {@code w}. Exact: with no roots
 * in it, nothing it is asked is beyond a {@link Value}.
 */
public record Quaternion(Value w, Value x, Value y, Value z) {

    public static final Quaternion ZERO = of(Value.ZERO);
    public static final Quaternion ONE = of(Value.ONE);

    public Quaternion {
        for (Value v : new Value[] {w, x, y, z}) {
            if (v.d().signum() != 0) {
                throw new IllegalArgumentException(v + " is not a fraction");
            }
        }
    }

    public static Quaternion of(Value w) {
        return new Quaternion(w, Value.ZERO, Value.ZERO, Value.ZERO);
    }

    /** The direction {@code (x, y, z)/c}. */
    public static Quaternion direction(long x, long y, long z, long c) {
        return new Quaternion(Value.ZERO, Value.of(x, c), Value.of(y, c), Value.of(z, c));
    }

    public Quaternion plus(Quaternion o) {
        return new Quaternion(add(w, o.w), add(x, o.x), add(y, o.y), add(z, o.z));
    }

    public Quaternion minus(Quaternion o) {
        return plus(o.negated());
    }

    public Quaternion negated() {
        return new Quaternion(w.negated(), x.negated(), y.negated(), z.negated());
    }

    /** This, then {@code o}. The order matters. */
    public Quaternion times(Quaternion o) {
        return new Quaternion(
                sum(mul(w, o.w), mul(x, o.x).negated(), mul(y, o.y).negated(), mul(z, o.z).negated()),
                sum(mul(w, o.x), mul(x, o.w), mul(y, o.z), mul(z, o.y).negated()),
                sum(mul(w, o.y), mul(y, o.w), mul(z, o.x), mul(x, o.z).negated()),
                sum(mul(w, o.z), mul(z, o.w), mul(x, o.y), mul(y, o.x).negated()));
    }

    public Quaternion times(Value v) {
        return new Quaternion(mul(w, v), mul(x, v), mul(y, v), mul(z, v));
    }

    /** How far this and {@code o} point the same way, as four numbers each. */
    public Value dot(Quaternion o) {
        return sum(mul(w, o.w), mul(x, o.x), mul(y, o.y), mul(z, o.z));
    }

    /** Its length, squared. */
    public Value square() {
        return dot(this);
    }

    public boolean isZero() {
        return w.isZero() && x.isZero() && y.isZero() && z.isZero();
    }

    private static Value add(Value a, Value b) {
        return a.plus(b).orElseThrow();
    }

    private static Value mul(Value a, Value b) {
        return a.times(b).orElseThrow();
    }

    private static Value sum(Value a, Value b, Value c, Value d) {
        return add(add(a, b), add(c, d));
    }

    @Override
    public String toString() {
        return "(" + (w.isZero() ? "" : w + "; ") + x + ", " + y + ", " + z + ")";
    }
}
