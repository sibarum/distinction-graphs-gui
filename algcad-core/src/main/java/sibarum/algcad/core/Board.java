package sibarum.algcad.core;

import dev.vexelray.runtime.api.TopicKind;
import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Turnable;
import sibarum.atchung.Topic;

import java.util.List;

/**
 * Everything the view shows, sent whole after every step.
 *
 * @param current the line the person is on
 * @param numbers the numbers in it that can be turned
 * @param reading what the lines say, which is the last answer while a newer one is worked out
 * @param message what there is to say, or empty
 * @param heard   the count of the last {@link DraftMessages.Typed} this has in it
 */
public record Board(List<Line> lines, int current, List<Number> numbers, Reading reading, Extent extent, Undoable undo,
                    String message, long heard) {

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
}
