package sibarum.algcad.core.lang;

import sibarum.algcad.core.lang.Program.Node;
import sibarum.algcad.core.lang.Program.Op;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Makes the nodes of a {@link Program}: the same one is never made twice, and slopes are made of the same nodes. */
final class Nodes {

    /** Where a slope is divided by, so that it is never by nothing. */
    private static final double LEAST = 1e-6;

    private final List<Node> nodes = new ArrayList<>();
    private final Map<Node, Integer> known = new HashMap<>();
    private final Map<Object, Integer> slots = new LinkedHashMap<>();
    private final List<Double> values = new ArrayList<>();
    private final Map<Integer, int[]> slopes = new HashMap<>();
    /** How many numbers can be turned. */
    private final int most;

    Nodes(int most) {
        this.most = most;
    }

    Nodes() {
        this(Program.SLOTS);
    }

    private int make(Op op, int a, int b, double value) {
        return known.computeIfAbsent(new Node(op, a, b, value), n -> {
            nodes.add(n);
            return nodes.size() - 1;
        });
    }

    int constant(double v) {
        return make(Op.CONST, 0, 0, v + 0.0);
    }

    /** The number called {@code key}, which can be turned. */
    int number(Object key, double value) {
        Integer slot = slots.get(key);
        if (slot == null) {
            if (values.size() == most) {
                return constant(value);
            }
            slot = values.size();
            slots.put(key, slot);
            values.add(value);
        }
        return make(Op.SLOT, slot, 0, 0);
    }

    int x() {
        return make(Op.X, 0, 0, 0);
    }

    int y() {
        return make(Op.Y, 0, 0, 0);
    }

    int z() {
        return make(Op.Z, 0, 0, 0);
    }

    private boolean is(int n, double v) {
        return nodes.get(n).op() == Op.CONST && nodes.get(n).value() == v;
    }

    int add(int a, int b) {
        return is(a, 0) ? b : is(b, 0) ? a : make(Op.ADD, Math.min(a, b), Math.max(a, b), 0);
    }

    int sub(int a, int b) {
        return is(b, 0) ? a : is(a, 0) ? neg(b) : a == b ? constant(0) : make(Op.SUB, a, b, 0);
    }

    int mul(int a, int b) {
        return is(a, 0) || is(b, 0) ? constant(0) : is(a, 1) ? b : is(b, 1) ? a
                : make(Op.MUL, Math.min(a, b), Math.max(a, b), 0);
    }

    int div(int a, int b) {
        return is(a, 0) ? a : is(b, 1) ? a : make(Op.DIV, a, b, 0);
    }

    int neg(int a) {
        return is(a, 0) ? a : nodes.get(a).op() == Op.NEG ? nodes.get(a).a() : make(Op.NEG, a, 0, 0);
    }

    int min(int a, int b) {
        return a == b ? a : make(Op.MIN, a, b, 0);
    }

    int max(int a, int b) {
        return a == b ? a : make(Op.MAX, a, b, 0);
    }

    int abs(int a) {
        return is(a, 1) ? a : of(Op.ABS, a);
    }

    int of(Op op, int a) {
        return make(op, a, 0, 0);
    }

    int power(int a, int n) {
        return n == 0 ? constant(1) : n == 1 ? a : n % 2 == 0 ? power(mul(a, a), n / 2) : mul(a, power(a, n - 1));
    }

    /** Whether {@code n} can be seen to be zero or more, whatever the point and however its numbers are turned. */
    boolean neverBelowZero(int n) {
        boolean[] so = new boolean[n + 1];
        for (int i = 0; i <= n; i++) {
            Node of = nodes.get(i);
            so[i] = switch (of.op()) {
                case CONST -> of.value() >= 0;
                case SQRT, ABS, EXP -> true;
                case MUL -> of.a() == of.b() || so[of.a()] && so[of.b()];
                case ADD, DIV, MIN -> so[of.a()] && so[of.b()];
                case MAX -> so[of.a()] || so[of.b()];
                case SLOT, X, Y, Z, SUB, NEG, SIGN, SIN, COS -> false;
            };
        }
        return so[n];
    }

    /** How fast {@code n} changes along x, y and z. */
    int[] slope(int n) {
        int[] done = slopes.get(n);
        if (done != null) {
            return done;
        }
        Node of = nodes.get(n);
        int[] out = new int[3];
        for (int i = 0; i < 3; i++) {
            int axis = i;
            out[i] = switch (of.op()) {
                case CONST, SLOT, SIGN -> constant(0);
                case X -> constant(axis == 0 ? 1 : 0);
                case Y -> constant(axis == 1 ? 1 : 0);
                case Z -> constant(axis == 2 ? 1 : 0);
                case ADD -> add(slope(of.a())[axis], slope(of.b())[axis]);
                case SUB -> sub(slope(of.a())[axis], slope(of.b())[axis]);
                case MUL -> add(mul(slope(of.a())[axis], of.b()), mul(of.a(), slope(of.b())[axis]));
                case DIV -> div(sub(slope(of.a())[axis], mul(n, slope(of.b())[axis])), of.b());
                case NEG -> neg(slope(of.a())[axis]);
                case SQRT -> div(slope(of.a())[axis], max(mul(constant(2), n), constant(LEAST)));
                case ABS -> mul(of(Op.SIGN, of.a()), slope(of.a())[axis]);
                case SIN -> mul(of(Op.COS, of.a()), slope(of.a())[axis]);
                case COS -> neg(mul(of(Op.SIN, of.a()), slope(of.a())[axis]));
                case EXP -> mul(n, slope(of.a())[axis]);
                // A shape is made of these, and is a distance already; or it is a root kept from going below zero.
                case MIN, MAX -> slope(of.a())[axis];
            };
        }
        slopes.put(n, out);
        return out;
    }

    /** {@code n}, which is zero at a wall, as about how far away the wall is: divided by its own slope. */
    int distance(int n) {
        int[] s = slope(n);
        int squares = add(add(mul(s[0], s[0]), mul(s[1], s[1])), mul(s[2], s[2]));
        return div(n, is(squares, 0) ? constant(1e-4) : max(of(Op.SQRT, squares), constant(1e-4)));
    }

    /** The program whose distance is {@code root}, with only the nodes it needs. */
    Program program(int root) {
        boolean[] needed = new boolean[nodes.size()];
        needed[root] = true;
        for (int i = root; i >= 0; i--) {
            Node n = nodes.get(i);
            if (needed[i] && n.op().ordinal() >= Op.ADD.ordinal()) {
                needed[n.a()] = true;
                needed[n.b()] |= two(n.op());
            }
        }
        int[] now = new int[nodes.size()];
        List<Node> kept = new ArrayList<>();
        for (int i = 0; i <= root; i++) {
            if (needed[i]) {
                Node n = nodes.get(i);
                now[i] = kept.size();
                kept.add(n.op().ordinal() < Op.ADD.ordinal() ? n
                        : new Node(n.op(), now[n.a()], two(n.op()) ? now[n.b()] : 0, 0));
            }
        }
        return new Program(new Program.Shape(kept, now[root]), values);
    }

    static boolean two(Op op) {
        return switch (op) {
            case ADD, SUB, MUL, DIV, MIN, MAX -> true;
            default -> false;
        };
    }
}
