package sibarum.distinctions.core;

import sibarum.atchung.Topic;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * The session, kept between runs: the {@link Editor} asks {@link ReadSession} what the last run left and tells
 * {@link WriteSession} what to keep for the next.
 *
 * <p>Each record sits beside its topic, and the topic is named by the record's type, so a part refers to it by the
 * type alone. Each record crosses as itself (README, <i>Messages</i>).
 */
public final class SessionMessages {

    private SessionMessages() {
    }

    /** Read back what the last session remembered, and what the command line named ({@link ReadSession}). */
    public static final Topic<Recall> RECALL_TOPIC = Topic.edge(Recall.class);

    public record Recall() {
    }

    /**
     * What there is to bring back, every path absolute and normalised: the folder shown, the files open in tab order,
     * the one in front, the command line's paths, and the folder the application started in, for when there is none.
     */
    public static final Topic<Recalled> RECALLED_TOPIC = Topic.edge(Recalled.class);

    public record Recalled(Optional<Path> folder, List<Path> files, Optional<Path> front, List<Path> arguments,
                           Path started) {
        public Recalled {
            files = List.copyOf(files);
            arguments = List.copyOf(arguments);
        }
    }

    /**
     * Keep the session for next time ({@link WriteSession}): the folder shown, the files open, the one in front. A
     * value, so the editor tells whether it changed with {@code equals}.
     */
    public static final Topic<Remember> REMEMBER_TOPIC = Topic.edge(Remember.class);

    public record Remember(Optional<Path> folder, List<Path> files, Optional<Path> front) {
        public Remember {
            files = List.copyOf(files);
        }
    }
}
