package sibarum.algcad;

import sibarum.atchung.Topic;

/** What the view tells itself about playing. */
final class PlayMessages {

    /** While it plays, several times a second: the slider and the time beside it are to say where it is. */
    record PlayTick() {
        static final Topic<PlayTick> TOPIC = Topic.edge(PlayTick.class);
    }

    private PlayMessages() {
    }
}
