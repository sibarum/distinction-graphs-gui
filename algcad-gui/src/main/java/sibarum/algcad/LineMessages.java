package sibarum.algcad;

import sibarum.atchung.Topic;

/** What the person does to the list of lines, other than type. */
final class LineMessages {

    /** A line has the keyboard. */
    record Focused(int line) {
        static final Topic<Focused> TOPIC = Topic.edge(Focused.class);
    }

    /** Up or down was pressed in a line. */
    record Stepped(int line, int by) {
        static final Topic<Stepped> TOPIC = Topic.edge(Stepped.class);
    }

    /** Alt and up or down was pressed in a line: it is the line that goes. */
    record Nudged(int line, int by) {
        static final Topic<Nudged> TOPIC = Topic.edge(Nudged.class);
    }

    /** A line is dragged to before this one, or after all of them ({@code Place.LAST}). */
    record Carried(int line, int before) {
        static final Topic<Carried> TOPIC = Topic.edge(Carried.class);
    }

    /** And let go of. */
    record Dropped(int line) {
        static final Topic<Dropped> TOPIC = Topic.edge(Dropped.class);
    }

    private LineMessages() {
    }
}
