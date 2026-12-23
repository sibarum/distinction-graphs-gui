package sibarum.distinctions.core.graph;

import java.util.List;
import java.util.Random;

/**
 * Gets things out of each other's way: cards, joints, and the wires between them. Only what is in the way moves, as
 * little as will do, and a place the person put somewhere never does. A graph with nothing in the way comes back as it
 * was, so a layout the person knows stays the one they know.
 */
public final class Clear {

    private static final int PASSES = 4;
    private static final int SHAKES = 60;
    /**
     * How many things may be looked at in all, some tenth of a second's worth: this runs in the explorer's step. A count and
     * not a clock, so that a graph comes out the same on any machine.
     */
    private static final int WORK = 1_500_000;
    private static final int ACROSS = 12;
    private static final int DOWN = 10;
    private static final double EDGE = .12;
    /** What has to be put right for a move to be worth making. A crossing is 2. */
    private static final double WORTH = .5;
    /** How far a wire passes from a joint that is not its own. */
    private static final double BESIDE = .04;
    private static final int SAMPLES = 12;

    private final Graph g;
    private final double[] x;
    private final double[] y;
    /** Each distinction's places, by index, and how much each weighs in where its joint is. */
    private final int[][] ends;
    private final double[][] weights;
    /** Each distinction's joint, where it is now. */
    private final double[] jx;
    private final double[] jy;
    private int work;

    private Clear(Graph g) {
        this.g = g;
        List<Place> places = g.places();
        x = new double[places.size()];
        y = new double[places.size()];
        for (int i = 0; i < x.length; i++) {
            x[i] = places.get(i).x();
            y[i] = places.get(i).y();
        }
        int n = g.distinctions().size();
        ends = new int[n][];
        weights = new double[n][];
        jx = new double[n];
        jy = new double[n];
        List<Integer> ids = places.stream().map(Place::id).toList();
        for (int k = 0; k < n; k++) {
            Distinction d = g.distinctions().get(k);
            ends[k] = d.places().stream().mapToInt(ids::indexOf).toArray();
            weights[k] = d.places().stream().mapToDouble(p -> p == d.a() || p == d.b() ? 1.5 : 1).toArray();
            joint(k);
        }
    }

    /** {@code g} with nothing in the way of anything else, as far as moving what the person did not place can do it. */
    public static Graph clear(Graph g) {
        Clear c = new Clear(g);
        c.settle();
        c.shake();
        Graph out = g;
        for (int i = 0; i < c.x.length; i++) {
            Place p = g.places().get(i);
            float x = (float) c.x[i];
            float y = (float) c.y[i];
            out = x == p.x() && y == p.y() ? out : out.with(p.id(), q -> q.at(x, y));
        }
        return out;
    }

    /** How much is in the way of something, in all; 0 when nothing is. */
    static double trouble(Graph g) {
        return new Clear(g).all();
    }

    private double all() {
        double all = 0;
        for (int i = 0; i < x.length; i++) {
            for (int j = i + 1; j < x.length; j++) {
                all += cards(i, j);
            }
            for (int k = 0; k < ends.length; k++) {
                all += under(k, i);
            }
        }
        for (int k = 0; k < ends.length; k++) {
            for (int o = k + 1; o < ends.length; o++) {
                all += between(k, o);
            }
        }
        return all;
    }

    /** Better each place in turn, until none can be. */
    private void settle() {
        boolean moved = true;
        for (int pass = 0; pass < PASSES && moved; pass++) {
            moved = false;
            for (int i = 0; i < x.length; i++) {
                moved |= work < WORK && free(i) && better(i);
            }
        }
    }

    /**
     * What moving one place at a time cannot put right: put all of a distinction in trouble somewhere else at once, settle,
     * and keep that only when the whole is better for it. The places tried are always the same ones, so a graph always
     * comes out one way.
     */
    private void shake() {
        double least = all();
        Random random = new Random(1);
        for (int go = 0; go < SHAKES && work < WORK && least >= WORTH && ends.length > 0; go++) {
            int k = random.nextInt(ends.length);
            double cx = .2 + .6 * random.nextDouble();
            double cy = .2 + .6 * random.nextDouble();
            double turn = 2 * Math.PI * random.nextDouble();
            if (trouble(ends[k][0]) < WORTH) {
                continue;
            }
            double[] wasX = x.clone();
            double[] wasY = y.clone();
            for (int e = 0; e < ends[k].length; e++) {
                if (free(ends[k][e])) {
                    double a = turn + 2 * Math.PI * e / ends[k].length;
                    put(ends[k][e], within(cx + .2 * Math.cos(a)), within(cy + .24 * Math.sin(a)));
                }
            }
            settle();
            double now = all();
            if (now < least - WORTH) {
                least = now;
            } else {
                for (int i = 0; i < x.length; i++) {
                    x[i] = wasX[i];
                    y[i] = wasY[i];
                }
                for (int i = 0; i < ends.length; i++) {
                    joint(i);
                }
            }
        }
    }

    private static double within(double v) {
        return Math.max(EDGE, Math.min(1 - EDGE, v));
    }

    private boolean free(int i) {
        return !g.places().get(i).placed();
    }

    private double cards(int i, int j) {
        return 30 * Spots.near(x[i] - x[j], y[i] - y[j], Spots.CARD_X, Spots.CARD_Y);
    }

    /** Move {@code i} to the best spot there is, if it is in the way of something and there is a better one. */
    private boolean better(int i) {
        if (trouble(i) < WORTH) {
            return false;
        }
        double fx = x[i];
        double fy = y[i];
        double least = cost(i) - WORTH;
        double bx = fx;
        double by = fy;
        for (int s = 0; s < (ACROSS + 1) * (DOWN + 1) + 16; s++) {
            int near = s - (ACROSS + 1) * (DOWN + 1);
            double tx = near < 0 ? EDGE + (1 - 2 * EDGE) * (s % (ACROSS + 1)) / ACROSS
                    : fx + Math.cos(near * Math.PI / 4) * (near < 8 ? .04 : .08);
            double ty = near < 0 ? EDGE + (1 - 2 * EDGE) * (s / (ACROSS + 1)) / DOWN
                    : fy + Math.sin(near * Math.PI / 4) * (near < 8 ? .04 : .08);
            if (tx < EDGE || tx > 1 - EDGE || ty < EDGE || ty > 1 - EDGE) {
                continue;
            }
            put(i, tx, ty);
            double cost = cost(i);
            if (cost < least) {
                least = cost;
                bx = tx;
                by = ty;
            }
        }
        put(i, bx, by);
        return bx != fx || by != fy || swapped(i);
    }

    /** Change {@code i} with whichever place it is best changed with: two wires that cross often need both ends moved. */
    private boolean swapped(int i) {
        double most = WORTH;
        int with = -1;
        for (int j = 0; j < x.length; j++) {
            if (j != i && free(j)) {
                double was = cost(i) + cost(j);
                swap(i, j);
                double saved = was - cost(i) - cost(j);
                swap(i, j);
                if (saved > most) {
                    most = saved;
                    with = j;
                }
            }
        }
        if (with >= 0) {
            swap(i, with);
        }
        return with >= 0;
    }

    private void swap(int i, int j) {
        double tx = x[i];
        double ty = y[i];
        put(i, x[j], y[j]);
        put(j, tx, ty);
    }

    private void put(int i, double tx, double ty) {
        x[i] = tx;
        y[i] = ty;
        for (int k = 0; k < ends.length; k++) {
            if (names(k, i)) {
                joint(k);
            }
        }
    }

    private void joint(int k) {
        double sx = 0;
        double sy = 0;
        double weight = 0;
        for (int e = 0; e < ends[k].length; e++) {
            sx += x[ends[k][e]] * weights[k][e];
            sy += y[ends[k][e]] * weights[k][e];
            weight += weights[k][e];
        }
        jx[k] = sx / weight;
        jy[k] = sy / weight;
    }

    private boolean names(int k, int place) {
        for (int e : ends[k]) {
            if (e == place) {
                return true;
            }
        }
        return false;
    }

    /** What is wrong with where {@code i} is; then how long its wires are, and how far it has come. */
    private double cost(int i) {
        double cost = trouble(i);
        for (int k = 0; k < ends.length; k++) {
            if (names(k, i)) {
                for (int e : ends[k]) {
                    double off = Math.hypot((x[e] - jx[k]) * Spots.WIDE, y[e] - jy[k]) - Spots.WIRE;
                    cost += 6 * off * off;
                }
            }
        }
        Place p = g.places().get(i);
        return cost + Math.hypot((x[i] - p.x()) * Spots.WIDE, y[i] - p.y());
    }

    /** Everything in the way that moving {@code i} could change: its card, and its distinctions' joints and wires. */
    private double trouble(int i) {
        double cost = 0;
        for (int j = 0; j < x.length; j++) {
            cost += j == i ? 0 : cards(i, j);
        }
        for (int k = 0; k < ends.length; k++) {
            if (!names(k, i)) {
                cost += under(k, i);
                continue;
            }
            for (int j = 0; j < x.length; j++) {
                cost += under(k, j);
            }
            for (int o = 0; o < ends.length; o++) {
                // Two that both name it are met twice, and counted once.
                cost += o == k || o < k && names(o, i) ? 0 : between(k, o);
            }
        }
        return cost;
    }

    /** What of distinction {@code k} is under card {@code j}: its joint, or a wire to another place. */
    private double under(int k, int j) {
        work++;
        double cost = 20 * Spots.near(jx[k] - x[j], jy[k] - y[j], Spots.JOINT_X, Spots.JOINT_Y);
        for (int e : ends[k]) {
            if (Math.max(jx[k], x[e]) < x[j] - Spots.WIRE_X || Math.min(jx[k], x[e]) > x[j] + Spots.WIRE_X
                    || Math.max(jy[k], y[e]) < y[j] - Spots.WIRE_Y || Math.min(jy[k], y[e]) > y[j] + Spots.WIRE_Y) {
                continue;   // nowhere near it
            }
            double most = 0;
            for (int s = 1; e != j && s < SAMPLES; s++) {
                double t = (double) s / SAMPLES;
                most = Math.max(most, Spots.near(jx[k] + (x[e] - jx[k]) * t - x[j], jy[k] + (y[e] - jy[k]) * t - y[j],
                        Spots.WIRE_X, Spots.WIRE_Y));
            }
            cost += most > 0 ? 4 + 4 * most : 0;
        }
        return cost;
    }

    /** What two distinctions do to each other: joints together, wires crossing, a wire of one over the other's joint. */
    private double between(int k, int o) {
        work++;
        double cost = 10 * Spots.near(jx[k] - jx[o], jy[k] - jy[o], Spots.JOINT_X, Spots.JOINT_Y);
        for (int e : ends[k]) {
            cost += over(k, e, o);
            for (int f : ends[o]) {
                cost += e != f && Spots.crosses(jx[k], jy[k], x[e], y[e], jx[o], jy[o], x[f], y[f]) ? 2 : 0;
            }
        }
        for (int f : ends[o]) {
            cost += over(o, f, k);
        }
        return cost;
    }

    /** What the wire from {@code k}'s joint to place {@code e} costs by running over {@code o}'s joint. */
    private double over(int k, int e, int o) {
        double wx = (x[e] - jx[k]) * Spots.WIDE;
        double wy = y[e] - jy[k];
        double ox = (jx[o] - jx[k]) * Spots.WIDE;
        double oy = jy[o] - jy[k];
        double t = Math.max(0, Math.min(1, (ox * wx + oy * wy) / Math.max(wx * wx + wy * wy, 1e-9)));
        double far = Math.hypot(ox - wx * t, oy - wy * t);
        return far < BESIDE ? 3 + 3 * (1 - far / BESIDE) : 0;
    }
}
