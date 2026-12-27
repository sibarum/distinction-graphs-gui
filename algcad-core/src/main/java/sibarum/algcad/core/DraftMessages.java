package sibarum.algcad.core;

import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Reading;
import sibarum.atchung.Topic;

import java.util.List;

/** What the person asks of the {@link Drafter}, and what it asks of the jobs. What a flow's step takes has no topic. */
public final class DraftMessages {

    /** Line {@code line} now says {@code text}. {@code count} goes up with each, and comes back as {@link Board#heard}. */
    public record Typed(int line, String text, long count) {
    }

    /** Begin a line after this one. */
    public record After(int line) {
    }

    /** The person went to this line. */
    public record GoTo(int line) {
    }

    /** One line up ({@code -1}) or down ({@code 1}) from this one. */
    public record Step(int line, int by) {
    }

    /** Take away the line the person is on. */
    public record Remove() {
    }

    /** Write what a button writes. */
    public record Make(Making what) {
    }

    /** Turn number {@code which} of a line {@code part} of the way. */
    public record Turn(int line, int which, double part) {
    }

    /** The person let go of a number. */
    public record LetGo() {
    }

    public record Undo() {
    }

    public record Redo() {
    }

    /** Read these ({@link Study}). {@code made} says which, so that an answer to something older is known to be. */
    public record Read(long made, List<Line> lines) {
        public Read {
            lines = List.copyOf(lines);
        }
    }

    public static final Topic<Read> READ_TOPIC = Topic.edge(Read.class);

    /** What those say, with volumes among the notes, and where what is drawn is. */
    public record Studied(long made, Reading reading, Extent extent) {
    }

    public static final Topic<Studied> STUDIED_TOPIC = Topic.edge(Studied.class);

    /** Read what was kept ({@link Recalls}). */
    public record Recall() {
    }

    public static final Topic<Recall> RECALL_TOPIC = Topic.edge(Recall.class);

    /** @param lines what was kept, or null when nothing was; @param problem why it could not be read, or empty */
    public record Recalled(String lines, String problem) {
    }

    public static final Topic<Recalled> RECALLED_TOPIC = Topic.edge(Recalled.class);

    /** Keep this ({@link Keeps}). */
    public record Keep(String lines) {
    }

    public static final Topic<Keep> KEEP_TOPIC = Topic.edge(Keep.class);

    /** @param problem what went wrong, or empty */
    public record Kept(String problem) {
    }

    public static final Topic<Kept> KEPT_TOPIC = Topic.edge(Kept.class);

    private DraftMessages() {
    }
}
