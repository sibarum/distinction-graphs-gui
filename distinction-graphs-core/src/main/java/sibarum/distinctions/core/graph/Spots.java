package sibarum.distinctions.core.graph;

import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntFunction;

/**
 * Where what is new goes: clear of every card, its joint and wires clear of them too, crossing as little as can be, and
 * near what it is connected to. What is there already then makes way where it has to ({@link Clear}). Spots are
 * fractions of the canvas, taken to be {@link #WIDE} times as wide as tall.
 */
public final class Spots {

    static final double WIDE = 1.3;
    /** How far apart two cards' middles are, across or down, when neither is near the other. */
    static final double CARD_X = .215;
    static final double CARD_Y = .17;
    /** The same for a card and a joint, and for a card and a wire. */
    static final double JOINT_X = .13;
    static final double JOINT_Y = .11;
    static final double WIRE_X = .09;
    static final double WIRE_Y = .055;
    static final double WIRE = .27;
    private static final int ACROSS = 24;
    private static final int DOWN = 20;
    private static final int PASSES = 4;
    private static final int SAMPLES = 12;

    private Spots() {
    }

    /** Where a distinction's joint is: between its places, nearer its sides, so that two on the same places are apart. */
    public static float[] middle(Distinction d, IntFunction<float[]> where) {
        float x = 0;
        float y = 0;
        float weight = 0;
        for (int p : d.places()) {
            float much = p == d.a() || p == d.b() ? 1.5f : 1;
            float[] at = where.apply(p);
            x += at[0] * much;
            y += at[1] * much;
            weight += much;
        }
        return new float[] {x / weight, y / weight};
    }

    /** {@code g} with the places {@code fresh} put where they are clearest. {@code by} is the distinction they came with. */
    static Graph settle(Graph g, Set<Integer> fresh, OptionalInt by) {
        Scene scene = new Scene(g, fresh, by);
        for (int pass = 0; pass < PASSES; pass++) {
            for (int i = 0; i < scene.x.length; i++) {
                if (scene.fresh[i]) {
                    scene.best(i, pass == 0);
                }
            }
        }
        Graph out = g;
        for (int i = 0; i < scene.x.length; i++) {
            if (scene.fresh[i]) {
                float x = (float) scene.x[i];
                float y = (float) scene.y[i];
                out = out.with(g.places().get(i).id(), p -> p.at(x, y));
            }
        }
        return Clear.clear(out);
    }

    /** 1 when two things are in one spot, going to 0 where they are clear of each other. */
    static double near(double dx, double dy, double w, double h) {
        return Math.max(0, 1 - Math.max(Math.abs(dx) / w, Math.abs(dy) / h));
    }

    /** Whether the line from a to b crosses the one from c to d. */
    static boolean crosses(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy) {
        return side(ax, ay, bx, by, cx, cy) != side(ax, ay, bx, by, dx, dy)
                && side(cx, cy, dx, dy, ax, ay) != side(cx, cy, dx, dy, bx, by);
    }

    private static boolean side(double ax, double ay, double bx, double by, double cx, double cy) {
        return (bx - ax) * (cy - ay) > (by - ay) * (cx - ax);
    }

    /** The graph as numbers, and what is wrong with it as one. */
    private static final class Scene {
        final double[] x;
        final double[] y;
        final boolean[] fresh;
        /** Whether it has a spot yet: before that it is in nothing's way. */
        final boolean[] put;
        final Distinction[] all;
        final Graph g;
        final int by;

        Scene(Graph g, Set<Integer> fresh, OptionalInt by) {
            this.g = g;
            int n = g.places().size();
            x = new double[n];
            y = new double[n];
            this.fresh = new boolean[n];
            put = new boolean[n];
            for (int i = 0; i < n; i++) {
                Place p = g.places().get(i);
                x[i] = p.x();
                y[i] = p.y();
                this.fresh[i] = fresh.contains(p.id());
                put[i] = !this.fresh[i];
            }
            all = g.distinctions().toArray(Distinction[]::new);
            int found = -1;
            for (int i = 0; i < all.length; i++) {
                found = by.isPresent() && all[i].id() == by.getAsInt() ? i : found;
            }
            this.by = found;
        }

        void best(int i, boolean first) {
            double least = first ? Double.MAX_VALUE : cost(i);
            double bx = x[i];
            double by = y[i];
            double sx = x[i];
            double sy = y[i];
            put[i] = true;
            for (int a = 0; a <= ACROSS; a++) {
                for (int d = 0; d <= DOWN; d++) {
                    x[i] = .12 + .76 * a / ACROSS;
                    y[i] = .12 + .76 * d / DOWN;
                    // The last term only decides between spots as good as each other: the nearest to where it began.
                    double cost = cost(i) + 1e-3 * Math.hypot(x[i] - sx, y[i] - sy);
                    if (cost < least - 1e-9) {
                        least = cost;
                        bx = x[i];
                        by = y[i];
                    }
                }
            }
            x[i] = bx;
            y[i] = by;
        }

        private double[] joint(Distinction d) {
            double sx = 0;
            double sy = 0;
            double weight = 0;
            for (int id : d.places()) {
                int p = index(id);
                if (put[p]) {
                    double much = id == d.a() || id == d.b() ? 1.5 : 1;
                    sx += x[p] * much;
                    sy += y[p] * much;
                    weight += much;
                }
            }
            return new double[] {sx / weight, sy / weight};
        }

        private int index(int id) {
            for (int i = 0; i < x.length; i++) {
                if (g.places().get(i).id() == id) {
                    return i;
                }
            }
            throw new IllegalArgumentException("no place " + id);
        }

        /** What is wrong with where {@code i} is, and with the new distinction's joint and wires. */
        private double cost(int i) {
            double cost = 0;
            for (int j = 0; j < x.length; j++) {
                if (j != i && put[j]) {
                    cost += 30 * near(x[i] - x[j], y[i] - y[j], CARD_X, CARD_Y);
                }
            }
            for (int k = 0; k < all.length; k++) {
                double[] at = joint(all[k]);
                if (k != by) {
                    cost += 20 * near(at[0] - x[i], at[1] - y[i], JOINT_X, JOINT_Y);
                    for (int id : all[k].places()) {
                        int p = index(id);
                        cost += p == i ? 0 : through(at, p, i);
                    }
                }
            }
            return by < 0 ? cost : cost + connected();
        }

        private double connected() {
            double cost = 0;
            double[] at = joint(all[by]);
            for (int j = 0; j < x.length; j++) {
                cost += put[j] ? 20 * near(at[0] - x[j], at[1] - y[j], JOINT_X, JOINT_Y) : 0;
            }
            for (int id : all[by].places()) {
                int p = index(id);
                if (!put[p]) {
                    continue;
                }
                double off = Math.hypot((x[p] - at[0]) * WIDE, y[p] - at[1]) - WIRE;
                cost += 12 * off * off;
                for (int j = 0; j < x.length; j++) {
                    cost += j != p && put[j] ? through(at, p, j) : 0;
                }
                for (int k = 0; k < all.length; k++) {
                    if (k != by) {
                        double[] other = joint(all[k]);
                        cost += 5 * near(at[0] - other[0], at[1] - other[1], JOINT_X, JOINT_Y);
                        for (int o : all[k].places()) {
                            cost += o != id && crosses(at, p, other, index(o)) ? 2 : 0;
                        }
                    }
                }
            }
            return cost;
        }

        /** What a wire from {@code joint} to place {@code p} costs by running over the card of place {@code j}. */
        private double through(double[] joint, int p, int j) {
            double most = 0;
            for (int s = 1; s < SAMPLES; s++) {
                double t = (double) s / SAMPLES;
                most = Math.max(most, near(joint[0] + (x[p] - joint[0]) * t - x[j], joint[1] + (y[p] - joint[1]) * t - y[j],
                        WIRE_X, WIRE_Y));
            }
            return most > 0 ? 4 + 4 * most : 0;
        }

        private boolean crosses(double[] a, int p, double[] b, int q) {
            return Spots.crosses(a[0], a[1], x[p], y[p], b[0], b[1], x[q], y[q]);
        }
    }
}
