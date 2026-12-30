package sibarum.algcad.core;

import sibarum.atchung.Topic;

/** What is asked about the panels beside the picture. */
public final class PanelMessages {

    /** Keep how wide a panel was made ({@link Widths}). @param panel its name @param dp its width */
    public record KeepWidth(String panel, float dp) {
    }

    public static final Topic<KeepWidth> KEEP_WIDTH_TOPIC = Topic.edge(KeepWidth.class);

    /** @param problem what went wrong, or empty */
    public record KeptWidth(String problem) {
    }

    public static final Topic<KeptWidth> KEPT_WIDTH_TOPIC = Topic.edge(KeptWidth.class);

    private PanelMessages() {
    }
}
