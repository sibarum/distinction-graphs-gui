package sibarum.distinctions;

import dev.vexelray.gui.core.Addressed;
import dev.vexelray.runtime.api.TopicKind;
import sibarum.atchung.Topic;
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.Picked;

/**
 * What the person does on the canvas, said the way a widget says what is done to it: addressed by what it was done to
 * ({@code main.place.golden-3}), so that a flow can start on it and follow it. A canvas has no widget to say it, so
 * these are the application's own, and implementing {@link Addressed} is all that takes.
 */
final class CanvasMessages {

    /** Pressed and let go in one spot, or Enter on it: this is what the person wants to look at. */
    record Tapped(String on, Picked what) implements Addressed {

        static final Topic<Tapped> TOPIC = Addressed.edge(Tapped.class);

        @Override
        public Object address() {
            return on;
        }
    }

    /** A place is held and is now here. A state: only where it is matters, not every spot it went through. */
    record Dragged(String on, int place, At at) implements Addressed {

        @TopicKind(TopicKind.Kind.KEYED_STATE)
        static final Topic<Dragged> TOPIC = Addressed.state(Dragged.class, Dragged::on);

        @Override
        public Object address() {
            return on;
        }
    }

    /** It was let go, here. */
    record Dropped(String on, int place, At at) implements Addressed {

        static final Topic<Dropped> TOPIC = Addressed.edge(Dropped.class);

        @Override
        public Object address() {
            return on;
        }
    }

    /** The pointer came over it, or left it. */
    record Hovered(String on, Picked what, boolean over) implements Addressed {

        static final Topic<Hovered> TOPIC = Addressed.edge(Hovered.class);

        @Override
        public Object address() {
            return on;
        }
    }

    private CanvasMessages() {
    }
}
