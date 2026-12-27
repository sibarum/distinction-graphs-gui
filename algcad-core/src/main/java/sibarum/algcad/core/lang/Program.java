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
        List<Node> nodes = shape.nodes();
        for (int i = 0; i < room.length; i++) {
            Node n = nodes.get(i);
            room[i] = switch (n.op()) {
                case CONST -> n.value();
                case SLOT -> values.get(n.a());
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
}
