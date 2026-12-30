package sibarum.algcad.core;

import dev.vexelray.runtime.api.TopicKind;
import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Track;
import sibarum.algcad.core.lang.Turnable;
import sibarum.atchung.Topic;

import java.util.List;
import java.util.stream.Stream;

/**
 * Everything the view shows, sent whole after every step.
 *
 * @param current the line the person is on
 * @param numbers the numbers in it that can be turned
 * @param reading what the lines say, which is the last answer while a newer one is worked out
 * @param extent  where what is drawn is, and the volumes in the reading: these are measured after it is read, and may be a little behind
 * @param message what there is to say, or empty
 * @param previous what the drawing that can be brought back is called, which may be empty, or null when none can be
 * @param track   where the particle goes, which is the last answer while a newer one is worked out
 * @param heard   the count of the last {@link DraftMessages.Typed} this has in it
 */
public record Board(List<Line> lines, int current, List<Number> numbers, Reading reading, Extent extent, Undoable undo,
                    String message, String previous, Track track, long heard) {

    /** @param most what its slider ends at, which stays while it is dragged */
    public record Number(Turnable number, int most) {
    }

    /** @param made how many changes were ever made, @param era how many times the past was forgotten */
    public record Undoable(long era, long made, int past, int next) {
    }

    @TopicKind(TopicKind.Kind.STATE)
    public static final Topic<Board> TOPIC = Topic.state(Board.class);

    public Board {
        lines = List.copyOf(lines);
        numbers = List.copyOf(numbers);
    }

    /** What the drawing is called, or empty. */
    public String name() {
        return name(lines.stream().map(Line::text));
    }

    /** The first remark is what a drawing is called. */
    static String name(Stream<String> lines) {
        return lines.map(String::strip).filter(t -> t.startsWith("#")).findFirst().map(t -> t.replaceFirst("^#+\\s*", "")).orElse("");
    }

    /** Whether nothing is written yet. */
    public boolean blank() {
        return lines.stream().allMatch(l -> l.text().isBlank());
    }
}
