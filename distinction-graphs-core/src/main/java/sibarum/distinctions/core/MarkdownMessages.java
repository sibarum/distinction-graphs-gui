package sibarum.distinctions.core;

import sibarum.atchung.Topic;

import java.util.List;

/**
 * Markdown in colour: a tab showing a Markdown file asks {@link MarkText} for its spans whenever its text changes,
 * and lays them on as they come back. The view and the job talk directly; the {@link Editor} is not in it.
 *
 * <p>Each record sits beside its topic, and the topic is named by the record's type, so a part refers to it by the
 * type alone. Each record crosses as itself (README, <i>Messages</i>).
 */
public final class MarkdownMessages {

    private MarkdownMessages() {
    }

    /** Colour a Markdown document ({@link MarkText}): its text as of {@code version}, and the colours to use. */
    public static final Topic<Mark> MARK_TOPIC = Topic.edge(Mark.class);

    public record Mark(String field, String text, long version, Markdown.Style style) {
    }

    /** The spans for {@link Mark}'s text; a tab drops any whose {@code version} its text has moved past. */
    public static final Topic<Marked> MARKED_TOPIC = Topic.edge(Marked.class);

    public record Marked(String field, long version, List<dev.vexelray.gui.core.text.Span> spans) {
        public Marked {
            spans = List.copyOf(spans);
        }
    }
}
