package sibarum.algcad.core.lang;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a particle is at every moment, worked out before it is played: so to pause, go back or go to a time is only to ask.
 *
 * @param places x, y and z, {@link #EACH} times a second. It ends early where the particle could not be followed further
 */
public record Track(List<Float> places) {

    public static final Track NONE = new Track(List.of());

    public static final int EACH = 60;
    /** How long it is. */
    public static final int SECONDS = 60;
    /** How many steps go into one place. */
    private static final int STEPS = 4;
    /** Further out than this it is gone. */
    private static final double FAR = 1e5;

    public Track {
        places = List.copyOf(places);
    }

    /** Fourth order steps, all of one size. */
    public static Track of(Motion m) {
        double[][] room = m.pull().stream().map(Program::room).toArray(double[][]::new);
        double[] now = {m.at().x(), m.at().y(), m.at().z(), m.rate().x(), m.rate().y(), m.rate().z()};
        double[][] k = new double[4][6];
        double[] mid = new double[6];
        double[] rate = new double[3];
        double h = 1.0 / (EACH * STEPS);
        List<Float> out = new ArrayList<>((SECONDS * EACH + 1) * 3);
        for (int i = 0; i <= SECONDS * EACH * STEPS; i++) {
            for (double v : now) {
                if (!(Math.abs(v) < FAR)) {   // nor is what is not a number
                    return new Track(out);
                }
            }
            if (i % STEPS == 0) {
                for (int a = 0; a < 3; a++) {
                    out.add((float) now[a]);
                }
            }
            change(m, room, rate, now, k[0]);
            change(m, room, rate, along(now, k[0], h / 2, mid), k[1]);
            change(m, room, rate, along(now, k[1], h / 2, mid), k[2]);
            change(m, room, rate, along(now, k[2], h, mid), k[3]);
            for (int j = 0; j < 6; j++) {
                now[j] += h / 6 * (k[0][j] + 2 * k[1][j] + 2 * k[2][j] + k[3][j]);
            }
        }
        return new Track(out);
    }

    private static double[] along(double[] from, double[] change, double by, double[] out) {
        for (int j = 0; j < 6; j++) {
            out[j] = from[j] + by * change[j];
        }
        return out;
    }

    private static void change(Motion m, double[][] room, double[] rate, double[] at, double[] out) {
        System.arraycopy(at, 3, rate, 0, 3);
        for (int a = 0; a < 3; a++) {
            out[a] = at[3 + a];
            out[3 + a] = m.pull().get(a).at(at[0], at[1], at[2], room[a], rate);
        }
    }

    public boolean none() {
        return places.isEmpty();
    }

    /** When it ends. */
    public double seconds() {
        return none() ? 0 : (places.size() / 3 - 1) / (double) EACH;
    }

    /** Where it is after {@code seconds} along x, y or z, which are 0, 1 and 2. Past either end it is at that end. */
    public float at(double seconds, int axis) {
        int last = places.size() / 3 - 1;
        double place = Math.clamp(seconds * EACH, 0, last);
        int before = Math.min((int) place, Math.max(0, last - 1));
        float from = places.get(before * 3 + axis);
        return from + (float) (place - before) * (places.get(Math.min(before + 1, last) * 3 + axis) - from);
    }

    /** What to look at to see all of it. */
    public Extent extent() {
        if (none()) {
            return Extent.NOTHING;
        }
        double[] low = {FAR, FAR, FAR};
        double[] high = {-FAR, -FAR, -FAR};
        for (int i = 0; i < places.size(); i++) {
            low[i % 3] = Math.min(low[i % 3], places.get(i));
            high[i % 3] = Math.max(high[i % 3], places.get(i));
        }
        double across = Math.sqrt(sq(high[0] - low[0]) + sq(high[1] - low[1]) + sq(high[2] - low[2])) / 2;
        // One that hardly moves is not to be looked at from inside it, nor one that leaves from out of sight.
        return new Extent((low[0] + high[0]) / 2, (low[1] + high[1]) / 2, (low[2] + high[2]) / 2,
                Math.clamp(across * 1.1, .5, Extent.REACH), 0, false);
    }

    private static double sq(double v) {
        return v * v;
    }
}
