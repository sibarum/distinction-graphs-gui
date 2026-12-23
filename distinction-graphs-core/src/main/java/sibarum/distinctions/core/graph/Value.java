package sibarum.distinctions.core.graph;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An exact value: {@code (a + b·√d) / c}, whole numbers all, in lowest terms. With {@code d = -1} the root is {@code i}.
 *
 * <p>That is every value one opening reaches from fractions ({@code Core.lean}, {@code reach_all}, for one root). Two
 * values with different roots do not add or multiply into this shape, and the operations then answer empty, which says
 * <i>beyond this reading</i> and never <i>wrong</i>. Nothing is ever rounded: {@link #approximate} is for reading only.
 *
 * @param a the part without the root
 * @param b how many of the root; 0 exactly when {@code d} is 0
 * @param d what is under the root, with no square factor, never 1; 0 for none
 * @param c the denominator, positive
 */
public record Value(BigInteger a, BigInteger b, BigInteger d, BigInteger c) {

    public static final Value ZERO = of(0);
    public static final Value ONE = of(1);

    /** Primes up to here are divided out of a root; what is left is then squarefree if it is under this cubed. */
    private static final int SMALL = 10_000;
    private static final BigInteger SURE = BigInteger.valueOf(SMALL).pow(3);

    /** What a person may type. The limits are on typing: a value of any length is read back from a file. */
    private static final Pattern WRITTEN = Pattern.compile(
            "([+-]?)(\\d{1,40}(?:\\.\\d{1,20})?)?(i|√(\\d{1,12}))?(?:/(\\d{1,40}))?");

    private static final Pattern STORED = Pattern.compile("([+-]?)(\\d+(?:\\.\\d+)?)?(i|√(\\d+))?(?:/(\\d+))?");

    public Value {
        if (c.signum() == 0) {
            throw new IllegalArgumentException("a denominator is not 0");
        }
        if (b.signum() == 0 || d.signum() == 0) {
            b = BigInteger.ZERO;
            d = BigInteger.ZERO;
        }
        BigInteger g = a.gcd(b).gcd(c);
        if (c.signum() < 0) {
            g = g.negate();
        }
        a = a.divide(g);
        b = b.divide(g);
        c = c.divide(g);
    }

    public static Value of(long whole) {
        return fraction(BigInteger.valueOf(whole), BigInteger.ONE);
    }

    public static Value of(long top, long bottom) {
        return fraction(BigInteger.valueOf(top), BigInteger.valueOf(bottom));
    }

    private static Value fraction(BigInteger top, BigInteger bottom) {
        return new Value(top, BigInteger.ZERO, BigInteger.ZERO, bottom);
    }

    /**
     * What a person typed: {@code 3}, {@code -2/3}, {@code 0.5}, {@code i}, {@code -2i}, {@code √2}, {@code 3√5/2}. Empty
     * when it is none of these.
     */
    public static Optional<Value> parse(String text) {
        return parse(WRITTEN, text);
    }

    /** A given value as {@link #toString} wrote it, however long. */
    public static Optional<Value> stored(String text) {
        return parse(STORED, text);
    }

    private static Optional<Value> parse(Pattern written, String text) {
        String s = text.replace(" ", "").replace('−', '-').replaceAll("sqrt\\(?(\\d+)\\)?", "√$1");
        Matcher m = written.matcher(s);
        if (!m.matches() || m.group(2) == null && m.group(3) == null) {
            return Optional.empty();
        }
        BigDecimal n = m.group(2) == null ? BigDecimal.ONE : new BigDecimal(m.group(2));
        BigInteger bottom = m.group(5) == null ? BigInteger.ONE : new BigInteger(m.group(5));
        if (bottom.signum() == 0) {
            return Optional.empty();
        }
        BigInteger top = m.group(1).equals("-") ? n.unscaledValue().negate() : n.unscaledValue();
        Value many = fraction(top, bottom.multiply(BigInteger.TEN.pow(n.scale())));
        if (m.group(3) == null) {
            return Optional.of(many);
        }
        Value under = m.group(4) == null ? of(-1) : fraction(new BigInteger(m.group(4)), BigInteger.ONE);
        return under.root().flatMap(many::times);
    }

    public boolean isZero() {
        return a.signum() == 0 && b.signum() == 0;
    }

    public Value negated() {
        return new Value(a.negate(), b.negate(), d, c);
    }

    /** The sum, or empty when the two have different roots. */
    public Optional<Value> plus(Value o) {
        return root(o).map(r -> new Value(a.multiply(o.c).add(o.a.multiply(c)),
                b.multiply(o.c).add(o.b.multiply(c)), r, c.multiply(o.c)));
    }

    public Optional<Value> minus(Value o) {
        return plus(o.negated());
    }

    /** The product, or empty when the two have different roots. */
    public Optional<Value> times(Value o) {
        return root(o).map(r -> new Value(a.multiply(o.a).add(b.multiply(o.b).multiply(r)),
                a.multiply(o.b).add(b.multiply(o.a)), r, c.multiply(o.c)));
    }

    /** {@code this / o}, or empty when the two have different roots. {@code o} is not zero. */
    public Optional<Value> over(Value o) {
        if (o.isZero()) {
            throw new IllegalArgumentException("nothing is divided by 0 here: the solver says what 0 leaves open");
        }
        // 1/((a + b√d)/c) = c(a - b√d) / (a² - b²d), and the bottom is 0 only for 0, since d is no square.
        BigInteger size = o.a.multiply(o.a).subtract(o.b.multiply(o.b).multiply(o.d));
        return times(new Value(o.c.multiply(o.a), o.c.multiply(o.b).negate(), o.d, size));
    }

    /**
     * A root of this: the positive one, or a positive number of {@code i}. Empty when this has a root in it already, or
     * is too large to take the squares out of for certain.
     */
    public Optional<Value> root() {
        if (b.signum() != 0) {
            return Optional.empty();
        }
        // √(a/c) = √(a·c)/c
        BigInteger rest = a.multiply(c).abs();
        if (rest.signum() == 0) {
            return Optional.of(ZERO);
        }
        BigInteger out = BigInteger.ONE;
        BigInteger under = BigInteger.ONE;
        for (int p = 2; p <= SMALL; p++) {
            BigInteger prime = BigInteger.valueOf(p);
            if (prime.multiply(prime).compareTo(rest) > 0) {
                break;
            }
            int times = 0;
            for (BigInteger[] q = rest.divideAndRemainder(prime); q[1].signum() == 0; q = rest.divideAndRemainder(prime)) {
                rest = q[0];
                times++;
            }
            out = out.multiply(prime.pow(times / 2));
            under = times % 2 == 0 ? under : under.multiply(prime);
        }
        BigInteger[] square = rest.sqrtAndRemainder();
        if (square[1].signum() == 0) {
            out = out.multiply(square[0]);
        } else if (rest.compareTo(SURE) < 0) {
            under = under.multiply(rest);
        } else {
            return Optional.empty();
        }
        if (a.signum() < 0) {
            under = under.negate();
        }
        return Optional.of(under.equals(BigInteger.ONE) ? fraction(out, c)
                : new Value(BigInteger.ZERO, out, under, c));
    }

    /** The one root both can be written with, 0 for none; empty when they need two. */
    private Optional<BigInteger> root(Value o) {
        return d.signum() == 0 ? Optional.of(o.d) : o.d.signum() == 0 || o.d.equals(d) ? Optional.of(d) : Optional.empty();
    }

    /** About how much this is, for reading, when it is a real number that is not whole; empty otherwise. */
    public String approximate() {
        if (d.signum() < 0 || d.signum() == 0 && c.equals(BigInteger.ONE)) {
            return "";
        }
        MathContext mc = new MathContext(40);
        BigDecimal top = new BigDecimal(a).add(new BigDecimal(b).multiply(new BigDecimal(d).sqrt(mc), mc), mc);
        return top.divide(new BigDecimal(c), new MathContext(6)).stripTrailingZeros().toPlainString();
    }

    @Override
    public String toString() {
        String top;
        boolean sum = a.signum() != 0 && b.signum() != 0;
        if (b.signum() == 0) {
            top = a.toString();
        } else {
            String root = d.signum() > 0 ? "√" + d : d.equals(BigInteger.ONE.negate()) ? "i" : "i√" + d.negate();
            BigInteger many = b.abs();
            String part = many.equals(BigInteger.ONE) ? root : many + root;
            top = sum ? a + (b.signum() < 0 ? " - " : " + ") + part : (b.signum() < 0 ? "-" : "") + part;
        }
        return c.equals(BigInteger.ONE) ? top : (sum ? "(" + top + ")" : top) + "/" + c;
    }
}
