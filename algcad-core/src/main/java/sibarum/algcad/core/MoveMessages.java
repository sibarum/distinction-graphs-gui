package sibarum.algcad.core;

/** What the person asks of the {@link Drafter} about the order of the lines. */
public final class MoveMessages {

    /** Move this line one place up ({@code -1}) or down ({@code 1}). */
    public record Nudge(int line, int by) {
    }

    /** Put this line before another, or with {@link #LAST} after all of them. */
    public record Place(int line, int before) {
        public static final int LAST = 0;
    }

    private MoveMessages() {
    }
}
