package sibarum.algcad.core;

import sibarum.algcad.core.lang.Motion;
import sibarum.algcad.core.lang.Track;
import sibarum.atchung.Topic;

/** What the {@link Drafter} asks about what moves. */
public final class MotionMessages {

    /** Follow this from its start ({@link Follows}). */
    public record Follow(Motion motion) {
    }

    public static final Topic<Follow> FOLLOW_TOPIC = Topic.edge(Follow.class);

    /** Where it goes. */
    public record Followed(Follow of, Track track) {
    }

    public static final Topic<Followed> FOLLOWED_TOPIC = Topic.edge(Followed.class);

    private MotionMessages() {
    }
}
