package sibarum.distinctions.core.graph;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a place is in terms of one unknown {@code x}: a polynomial over a polynomial, exact, with nothing in common
 * between them and the bottom beginning with 1. The parts are written lowest power first, and nothing at all is 0.
 *
 * <p>Whoever makes one answers for the bottom not being 0 ({@link Loops}).
 */
record Ratio(List<Value> top, List<Value> bottom) {

    /** Two roots were needed at once, so this cannot be written. No stack: it is an answer, not a fault. */
    static final class Beyond extends RuntimeException {
        Beyond() {
            super("beyond this reading", null, false, false);
        }
    }

    static final Ratio X = new Ratio(List.of(Value.ZERO, Value.ONE), List.of(Value.ONE));

    static Ratio of(Value v) {
        return new Ratio(trim(List.of(v)), List.of(Value.ONE));
    }

    private static Ratio lowest(List<Value> top, List<Value> bottom) {
        List<Value> a = top;
        List<Value> b = bottom;
        while (!b.isEmpty()) {
            List<Value> rest = divide(a, b)[1];
            a = b;
            b = rest;
        }
        List<Value> t = divide(top, a)[0];
        List<Value> u = divide(bottom, a)[0];
        List<Value> lead = List.of(got(Value.ONE.over(u.get(u.size() - 1))));
        return new Ratio(times(t, lead), times(u, lead));
    }

    Ratio plus(Ratio o) {
        return lowest(plus(times(top, o.bottom), times(o.top, bottom)), times(bottom, o.bottom));
    }

    Ratio minus(Ratio o) {
        return plus(new Ratio(negated(o.top), o.bottom));
    }

    Ratio times(Ratio o) {
        return lowest(times(top, o.top), times(bottom, o.bottom));
    }

    /** {@code this / o}. {@code o} is not 0. */
    Ratio over(Ratio o) {
        return lowest(times(top, o.bottom), times(bottom, o.top));
    }

    /** The value this is whatever {@code x} is, or empty when that depends. */
    Optional<Value> constant() {
        return bottom.size() > 1 || top.size() > 1 ? Optional.empty()
                : Optional.of(top.isEmpty() ? Value.ZERO : top.get(0));
    }

    /** The highest power in it. */
    int degree() {
        return Math.max(top.size(), bottom.size()) - 1;
    }

    /** What has to be 0 for this and {@code o} to be the same, lowest power first; nothing when they always are. */
    List<Value> against(Ratio o) {
        return plus(times(top, o.bottom), negated(times(o.top, bottom)));
    }

    /** Whether {@code x} at {@code v} leaves this with a bottom of 0. */
    boolean brokenAt(Value v) {
        Value sum = Value.ZERO;
        for (int i = bottom.size() - 1; i >= 0; i--) {
            Optional<Value> next = sum.times(v).flatMap(bottom.get(i)::plus);
            if (next.isEmpty()) {
                return false;
            }
            sum = next.get();
        }
        return sum.isZero();
    }

    // ------------------------------------------------------------------ polynomials

    private static Value got(Optional<Value> v) {
        return v.orElseThrow(Beyond::new);
    }

    private static List<Value> trim(List<Value> p) {
        int n = p.size();
        while (n > 0 && p.get(n - 1).isZero()) {
            n--;
        }
        return List.copyOf(p.subList(0, n));
    }

    private static List<Value> plus(List<Value> a, List<Value> b) {
        List<Value> out = new ArrayList<>();
        for (int i = 0; i < Math.max(a.size(), b.size()); i++) {
            out.add(got((i < a.size() ? a.get(i) : Value.ZERO).plus(i < b.size() ? b.get(i) : Value.ZERO)));
        }
        return trim(out);
    }

    private static List<Value> negated(List<Value> a) {
        return a.stream().map(Value::negated).toList();
    }

    private static List<Value> times(List<Value> a, List<Value> b) {
        List<Value> out = new ArrayList<>();
        for (int i = 0; i < a.size() + b.size() - 1; i++) {
            Value sum = Value.ZERO;
            for (int j = Math.max(0, i - b.size() + 1); j <= Math.min(i, a.size() - 1); j++) {
                sum = got(sum.plus(got(a.get(j).times(b.get(i - j)))));
            }
            out.add(sum);
        }
        return a.isEmpty() || b.isEmpty() ? List.of() : trim(out);
    }

    /** {@code a / b}, and what is left over. {@code b} is not 0. */
    private static List<Value>[] divide(List<Value> a, List<Value> b) {
        Value lead = b.get(b.size() - 1);
        List<Value> many = new ArrayList<>();
        List<Value> rest = a;
        while (rest.size() >= b.size()) {
            List<Value> step = new ArrayList<>(java.util.Collections.nCopies(rest.size() - b.size(), Value.ZERO));
            step.add(got(rest.get(rest.size() - 1).over(lead)));
            many = new ArrayList<>(plus(many, step));
            rest = plus(rest, negated(times(step, b)));
        }
        @SuppressWarnings("unchecked")
        List<Value>[] out = new List[] {trim(many), rest};
        return out;
    }
}
