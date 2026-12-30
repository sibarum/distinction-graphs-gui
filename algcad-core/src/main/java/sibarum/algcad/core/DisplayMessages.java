package sibarum.algcad.core;

import sibarum.atchung.Topic;

/** What is asked about how the drawing is shown. */
public final class DisplayMessages {

    /** Keep which style was chosen ({@link Styles}). */
    public record KeepStyle(Style style) {
    }

    public static final Topic<KeepStyle> KEEP_STYLE_TOPIC = Topic.edge(KeepStyle.class);

    /** @param problem what went wrong, or empty */
    public record KeptStyle(String problem) {
    }

    public static final Topic<KeptStyle> KEPT_STYLE_TOPIC = Topic.edge(KeptStyle.class);

    private DisplayMessages() {
    }
}
