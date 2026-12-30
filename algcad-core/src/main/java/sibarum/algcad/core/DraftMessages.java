package sibarum.algcad.core;

import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Program;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Reading.Note;
import sibarum.atchung.Topic;

import java.util.List;
import java.util.Map;
import java.util.Optional;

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

    /** Begin a line after the last. */
    public record Add() {
    }

    /** Take away this line, or with {@link #HERE} the one the person is on. */
    public record Remove(int line) {
        public static final int HERE = 0;
    }

    /** Begin another drawing. This one can be brought back. */
    public record New() {
    }

    /** Go back to the drawing the last {@link New} put away. */
    public record BringBack() {
    }

    /** Write what a button writes. */
    public record Make(Making what) {
    }

    /** Turn number {@code which} of a line {@code part} of the way. */
    public record Turn(int line, int which, double part) {
    }

    /** The person let go of a number, or of a line. */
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

    /** What those say. */
    public record Studied(long made, Reading reading) {
    }

    public static final Topic<Studied> STUDIED_TOPIC = Topic.edge(Studied.class);

    /**
     * Measure what a reading said ({@link Measures}).
     *
     * @param made    which reading it is of
     * @param program what is drawn
     * @param volumes the shapes whose volume is asked, by the line that asks
     * @param point   whether a particle is drawn with it, which its answer says to who draws: that may be heard before the reading is
     */
    public record Measure(long made, Optional<Program> program, Map<Integer, Program> volumes, boolean point) {
        public Measure {
            volumes = Map.copyOf(volumes);
        }
    }

    public static final Topic<Measure> MEASURE_TOPIC = Topic.edge(Measure.class);

    /** @param extent where what is drawn is, @param volumes what to say under each line that asked */
    public record Measured(Measure of, Extent extent, Map<Integer, Note> volumes) {
        public Measured {
            volumes = Map.copyOf(volumes);
        }
    }

    public static final Topic<Measured> MEASURED_TOPIC = Topic.edge(Measured.class);

    /** Read what was kept ({@link Recalls}). */
    public record Recall() {
    }

    public static final Topic<Recall> RECALL_TOPIC = Topic.edge(Recall.class);

    /**
     * @param lines    what was kept, or null when nothing was
     * @param previous the drawing before it, or empty
     * @param problem  why it could not be read, or empty
     */
    public record Recalled(String lines, String previous, String problem) {
    }

    public static final Topic<Recalled> RECALLED_TOPIC = Topic.edge(Recalled.class);

    /** Keep this ({@link Keeps}). @param previous the drawing before it, or null when that is kept already */
    public record Keep(String lines, String previous) {
    }

    public static final Topic<Keep> KEEP_TOPIC = Topic.edge(Keep.class);

    /** @param problem what went wrong, or empty */
    public record Kept(String problem) {
    }

    public static final Topic<Kept> KEPT_TOPIC = Topic.edge(Kept.class);

    private DraftMessages() {
    }
}
