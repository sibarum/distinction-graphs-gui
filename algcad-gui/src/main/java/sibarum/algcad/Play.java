package sibarum.algcad;

/**
 * Where in its time a particle is: at {@code at} seconds, and if it is {@code on}, further since {@code since}, by
 * {@link System#nanoTime}.
 *
 * @param seconds when it ends
 */
record Play(boolean on, double at, long since, double seconds) {

    static final Play NONE = new Play(false, 0, 0, 0);

    double now(long nanos) {
        return Math.clamp(on ? at + (nanos - since) / 1e9 : at, 0, seconds);
    }

    boolean ended(long nanos) {
        return now(nanos) >= seconds;
    }

    Play from(double at, long nanos) {
        return new Play(on, at, nanos, seconds);
    }

    /** Played from where it is, or from the start when that is the end; or stopped there. */
    Play turned(long nanos) {
        return new Play(!on, !on && ended(nanos) ? 0 : now(nanos), nanos, seconds);
    }

    /** The same moment of another path. */
    Play of(double seconds, long nanos) {
        return new Play(on && seconds > 0, now(nanos), nanos, seconds);
    }
}
