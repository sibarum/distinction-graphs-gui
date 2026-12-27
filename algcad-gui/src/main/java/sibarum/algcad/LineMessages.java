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

    private LineMessages() {
    }
}
