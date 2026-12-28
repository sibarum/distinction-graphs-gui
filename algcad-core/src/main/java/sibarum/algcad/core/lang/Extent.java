package sibarum.algcad.core.lang;

/**
 * Where a shape is, and how much of it there is, found by asking its distance at many points.
 *
 * @param endless whether it reaches the edge of where it was looked for, so that {@code volume} and the rest are of a part
 */
public record Extent(double x, double y, double z, double radius, double volume, boolean endless) {

    /** What is looked at when there is nothing. */
    public static final Extent NOTHING = new Extent(0, 0, 0, 1.5, 0, false);

    /** How far from the middle it is looked for. */
    public static final double REACH = 6;
    private static final int COARSE = 48;
    private static final int FINE = 96;

    public static Extent of(Program p) {
        double[] room = p.room();
        double cell = 2 * REACH / COARSE;
        double[] low = {REACH, REACH, REACH};
        double[] high = {-REACH, -REACH, -REACH};
        double[] at = new double[3];
        for (int i = 0; i < COARSE; i++) {
            at[0] = -REACH + (i + .5) * cell;
            for (int j = 0; j < COARSE; j++) {
                at[1] = -REACH + (j + .5) * cell;
                for (int k = 0; k < COARSE; k++) {
                    at[2] = -REACH + (k + .5) * cell;
                    // Its corners are this far from its middle, so a wall in the cell is found, thin or not.
                    if (p.at(at[0], at[1], at[2], room) < cell * .87) {
                        for (int a = 0; a < 3; a++) {
                            low[a] = Math.min(low[a], at[a] - cell / 2);
                            high[a] = Math.max(high[a], at[a] + cell / 2);
                        }
                    }
                }
            }
        }
        if (low[0] > high[0]) {
            return NOTHING;
        }
        boolean endless = false;
        double[] step = new double[3];
        for (int a = 0; a < 3; a++) {
            endless |= low[a] <= -REACH || high[a] >= REACH;
            step[a] = (high[a] - low[a]) / FINE;
        }
        double soft = Math.cbrt(step[0] * step[1] * step[2]);
        double sum = 0;
        double[] inLow = high.clone();
        double[] inHigh = low.clone();
        for (int i = 0; i < FINE; i++) {
            at[0] = low[0] + (i + .5) * step[0];
            for (int j = 0; j < FINE; j++) {
                at[1] = low[1] + (j + .5) * step[1];
                for (int k = 0; k < FINE; k++) {
                    at[2] = low[2] + (k + .5) * step[2];
                    double d = p.at(at[0], at[1], at[2], room);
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

    private static double sq(double v) {
        return v * v;
    }
}
