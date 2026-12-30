package sibarum.algcad;

import sibarum.algcad.core.Style;
import sibarum.atchung.Topic;

/** What the person does to how the drawing is shown. */
final class StyleMessages {

    /** A style's tile was pressed. */
    record Chosen(Style style) {
        static final Topic<Chosen> TOPIC = Topic.edge(Chosen.class);
    }

    private StyleMessages() {
    }
}
