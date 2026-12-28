package sibarum.algcad.core.lang;

/**
 * Where a shape is, found by what its distance can be over whole boxes, and how much of it there is, by asking at many points.
 *
 * @param endless whether it reaches the edge of where it was looked for, so that {@code volume} and the rest are of a part
 */
public record Extent(double x, double y, double z, double radius, double volume, boolean endless) {

    /** What is looked at when there is nothing. */
    public static final Extent NOTHING = new Extent(0, 0, 0, 1.5, 0, false);

    /** How far from the middle it is looked for. */
    public static final double REACH = 6;
    /** How often what is looked at is halved each way: to 64 boxes. */
    private static final int HALVINGS = 6;
    private static final int ROUNDS = 8;
    private static final int FINE = 96;

    public static Extent of(Program p) {
        double[] low = {-REACH, -REACH, -REACH};
        double[] high = {REACH, REACH, REACH};
        Program.Range range = p.range();
        // Again within what was found, so that a small one is not measured by large steps.
        for (int round = 0; round < ROUNDS; round++) {
            double[] inLow = high.clone();
            double[] inHigh = low.clone();
            find(p, range, low, high, HALVINGS, inLow, inHigh);
            if (inLow[0] > inHigh[0]) {
                return NOTHING;
            }
            boolean smaller = false;
            for (int a = 0; a < 3; a++) {
                smaller |= inHigh[a] - inLow[a] < .75 * (high[a] - low[a]);
            }
            low = inLow;
            high = inHigh;
            if (!smaller) {
                break;
            }
        }
        double[] at = new double[3];
        double[] room = p.room();
        boolean endless = false;
        double[] step = new double[3];
        for (int a = 0; a < 3; a++) {
            step[a] = (high[a] - low[a]) / FINE;
        }
        double soft = Math.cbrt(step[0] * step[1] * step[2]);
        double sum = 0;
        double[] inLow = high.clone();
        double[] inHigh = low.clone();
        for (int i = 0; i < FINE; i++) {
            for (int j = 0; j < FINE; j++) {
                for (int k = 0; k < FINE; k++) {
                    // Each row is begun elsewhere in its first cell, or a flat wall would be as far from every point near it.
                    at[0] = low[0] + (i + begun(j, k)) * step[0];
                    at[1] = low[1] + (j + begun(k, i)) * step[1];
                    at[2] = low[2] + (k + begun(i, j)) * step[2];
                    double d = p.at(at[0], at[1], at[2], room);
                    if (d < soft) {
                        // What may be in a box is a little more than what is, so the edge itself is asked.
                        for (int a = 0; a < 3; a++) {
                            endless |= Math.abs(at[a]) > REACH - step[a];
                        }
                    }
                    // A cell the wall goes through counts in part, over less than the cell, as edges would be rounded.
                    double part = Math.clamp(.5 - d / (soft * .35), 0, 1);
                    if (part > 0) {
                        sum += part;
                        for (int a = 0; a < 3; a++) {
                            inLow[a] = Math.min(inLow[a], at[a]);
                            inHigh[a] = Math.max(inHigh[a], at[a]);
                        }
                    }
                }
            }
        }
        if (sum == 0) {
            return NOTHING;
        }
        double most = Math.max(inHigh[0] - inLow[0], Math.max(inHigh[1] - inLow[1], inHigh[2] - inLow[2])) / 2;
        double across = Math.sqrt(sq(inHigh[0] - inLow[0]) + sq(inHigh[1] - inLow[1]) + sq(inHigh[2] - inLow[2])) / 2;
        return new Extent((inLow[0] + inHigh[0]) / 2, (inLow[1] + inHigh[1]) / 2, (inLow[2] + inHigh[2]) / 2,
                Math.min(across, most * 1.5) + .02, sum * step[0] * step[1] * step[2], endless);
    }

    /** Widens {@code inLow} to {@code inHigh} to hold whatever of the shape may be in the box: all that is there, and maybe a little more. */
    private static void find(Program p, Program.Range range, double[] low, double[] high, int halvings, double[] inLow, double[] inHigh) {
        boolean held = true;
        for (int a = 0; a < 3; a++) {
            held &= low[a] >= inLow[a] && high[a] <= inHigh[a];
        }
        if (held || p.over(low, high, range) > 0) {
            return;
        }
        if (halvings == 0) {
            for (int a = 0; a < 3; a++) {
                inLow[a] = Math.min(inLow[a], low[a]);
                inHigh[a] = Math.max(inHigh[a], high[a]);
            }
            return;
        }
        double[] from = new double[3];
        double[] to = new double[3];
        for (int part = 0; part < 8; part++) {
            for (int a = 0; a < 3; a++) {
                double middle = (low[a] + high[a]) / 2;
                boolean upper = (part >> a & 1) == 1;
                from[a] = upper ? middle : low[a];
                to[a] = upper ? high[a] : middle;
            }
            find(p, range, from, to, halvings - 1, inLow, inHigh);
        }
    }

    /** Somewhere from 0 to 1, spread evenly over the rows. */
    private static double begun(int a, int b) {
        double v = a * .6180339887 + b * .7548776662;
        return v - Math.floor(v);
    }

    private static double sq(double v) {
        return v * v;
    }
}
