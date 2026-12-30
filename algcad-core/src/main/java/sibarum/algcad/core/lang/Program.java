package sibarum.algcad.core.lang;

import java.util.List;

/**
 * What is drawn, as a distance: nodes in order, each made of earlier ones, and no two the same, so a part used often is
 * worked out once. The CPU ({@link #at}) and the shader read the same nodes.
 *
 * <p>The numbers a person can turn are not in the nodes, which only say which one to read. So two programs that differ in
 * a number have the same {@link Shape}, and no shader is made again for it.
 */
public record Program(Shape shape, List<Double> values) {

    /** The most numbers that can be turned without a new shader. Any past these are written into the nodes. */
    public static final int SLOTS = 24;

    /** @param root the node that is the distance: below zero inside */
    public record Shape(List<Node> nodes, int root) {
        public Shape {
            nodes = List.copyOf(nodes);
        }
    }

    /** @param a the first node it is made of, or the slot of a {@link Op#SLOT}; {@code value} is only a {@link Op#CONST}'s */
    public record Node(Op op, int a, int b, double value) {
    }

    /** Of nothing: a wall is far from everywhere. */
    public static final Program NOTHING = new Program(new Shape(List.of(new Node(Op.CONST, 0, 0, 1e3)), 0), List.of());

    /** What a node does. */
    public enum Op { CONST, SLOT, X, Y, Z, ADD, SUB, MUL, DIV, NEG, SQRT, ABS, SIGN, MIN, MAX, SIN, COS, EXP }

    public Program {
        values = List.copyOf(values);
    }

    /** Room for {@link #at}. */
    public double[] room() {
        return new double[shape.nodes().size()];
    }

    /** The distance at a point: below zero inside. */
    public double at(double x, double y, double z, double[] room) {
        return at(x, y, z, room, NONE);
    }

    private static final double[] NONE = {};

    /** The same, with the first numbers {@code first} in place of its own. */
    double at(double x, double y, double z, double[] room, double[] first) {
        List<Node> nodes = shape.nodes();
        for (int i = 0; i < room.length; i++) {
            Node n = nodes.get(i);
            room[i] = switch (n.op()) {
                case CONST -> n.value();
                case SLOT -> n.a() < first.length ? first[n.a()] : values.get(n.a());
                case X -> x;
                case Y -> y;
                case Z -> z;
                case ADD -> room[n.a()] + room[n.b()];
                case SUB -> room[n.a()] - room[n.b()];
                case MUL -> room[n.a()] * room[n.b()];
                case DIV -> room[n.a()] / room[n.b()];
                case NEG -> -room[n.a()];
                case SQRT -> Math.sqrt(room[n.a()]);
                case ABS -> Math.abs(room[n.a()]);
                case SIGN -> Math.signum(room[n.a()]);
                case MIN -> Math.min(room[n.a()], room[n.b()]);
                case MAX -> Math.max(room[n.a()], room[n.b()]);
                case SIN -> Math.sin(room[n.a()]);
                case COS -> Math.cos(room[n.a()]);
                case EXP -> Math.exp(room[n.a()]);
            };
        }
        return room[shape.root()];
    }

    /** Room for {@link #over}. */
    public Range range() {
        int n = shape.nodes().size();
        return new Range(new double[n], new double[n]);
    }

    /** The least and most of each node over a box. What it is over the whole box is within these, which may be further apart. */
    public record Range(double[] low, double[] high) {

        private void set(int i, double from, double to) {
            // Not a number: nothing is known.
            low[i] = Double.isNaN(from) ? Double.NEGATIVE_INFINITY : from;
            high[i] = Double.isNaN(to) ? Double.POSITIVE_INFINITY : to;
        }

        private void product(int i, double a, double b, double c, double d) {
            double ac = times(a, c);
            double ad = times(a, d);
            double bc = times(b, c);
            double bd = times(b, d);
            set(i, Math.min(Math.min(ac, ad), Math.min(bc, bd)), Math.max(Math.max(ac, ad), Math.max(bc, bd)));
        }

        /** An end that has no end is only come near to, so nothing times it is nothing. */
        private static double times(double a, double b) {
            return a == 0 || b == 0 ? 0 : a * b;
        }

        /** The sine from {@code a} to {@code b}, which is 1 at each {@code top + 2πn} and -1 half way between. */
        private void wave(int i, double a, double b, double top) {
            double at = Math.cos(a - top);
            double to = Math.cos(b - top);
            set(i, passes(a, b, top + Math.PI) ? -1 : Math.min(at, to), passes(a, b, top) ? 1 : Math.max(at, to));
        }

        private static boolean passes(double a, double b, double at) {
            double turn = 2 * Math.PI;
            return !(Math.floor((b - at) / turn) < Math.ceil((a - at) / turn));
        }
    }

    /**
     * No more than the distance anywhere in the box from {@code from} to {@code to}. Where it is above zero, none of the shape
     * is in the box: unlike a distance, that holds however sharp the shape is.
     */
    public double over(double[] from, double[] to, Range r) {
        double[] low = r.low();
        double[] high = r.high();
        List<Node> nodes = shape.nodes();
        for (int i = 0; i < low.length; i++) {
            Node n = nodes.get(i);
            int a = n.a();
            int b = n.b();
            switch (n.op()) {
                case CONST -> r.set(i, n.value(), n.value());
                case SLOT -> r.set(i, values.get(a), values.get(a));
                case X -> r.set(i, from[0], to[0]);
                case Y -> r.set(i, from[1], to[1]);
                case Z -> r.set(i, from[2], to[2]);
                case ADD -> r.set(i, low[a] + low[b], high[a] + high[b]);
                case SUB -> r.set(i, low[a] - high[b], high[a] - low[b]);
                case MUL -> {
                    if (a == b) {   // a square is not below zero
                        double most = Math.max(Math.abs(low[a]), Math.abs(high[a]));
                        double least = low[a] <= 0 && high[a] >= 0 ? 0 : Math.min(Math.abs(low[a]), Math.abs(high[a]));
                        r.set(i, least * least, most * most);
                    } else {
                        r.product(i, low[a], high[a], low[b], high[b]);
                    }
                }
                case DIV -> {
                    if (low[b] <= 0 && high[b] >= 0) {
                        r.set(i, Double.NaN, Double.NaN);
                    } else {
                        r.product(i, low[a], high[a], 1 / high[b], 1 / low[b]);
                    }
                }
                case NEG -> r.set(i, -high[a], -low[a]);
                case SQRT -> r.set(i, Math.sqrt(Math.max(low[a], 0)), Math.sqrt(Math.max(high[a], 0)));
                case ABS -> r.set(i, low[a] <= 0 && high[a] >= 0 ? 0 : Math.min(Math.abs(low[a]), Math.abs(high[a])),
                        Math.max(Math.abs(low[a]), Math.abs(high[a])));
                case SIGN -> r.set(i, Math.signum(low[a]), Math.signum(high[a]));
                case MIN -> r.set(i, Math.min(low[a], low[b]), Math.min(high[a], high[b]));
                case MAX -> r.set(i, Math.max(low[a], low[b]), Math.max(high[a], high[b]));
                case SIN -> r.wave(i, low[a], high[a], Math.PI / 2);
                case COS -> r.wave(i, low[a], high[a], 0);
                case EXP -> r.set(i, Math.exp(low[a]), Math.exp(high[a]));
            }
        }
        return low[shape.root()];
    }
}
