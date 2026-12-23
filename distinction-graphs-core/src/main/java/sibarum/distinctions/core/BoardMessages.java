package sibarum.distinctions.core;

import sibarum.atchung.Topic;
import sibarum.distinctions.core.graph.Graph;

import java.util.Map;

/**
 * What the explorer and the parts around it tell each other. What the person asks arrives as a flow's step instead
 * ({@code -gui}'s {@code ExplorerFlows}), so its records are here but have no topic.
 */
public final class BoardMessages {

    /** Open the example, or the graph of the person's own, with this key. */
    public record Open(String key) {
    }

    /** Pick a place or a distinction, or nothing. With something half done to two places, the other of them. */
    public record Pick(Picked what) {
    }

    /** Give the picked place what was typed; nothing typed lets it go. */
    public record Give(String text) {
    }

    /** Let the picked place go: its value is for the graph to say again. */
    public record LetGo() {
    }

    /** Exchange the sides of the opened pair the pick is about. */
    public record Exchange() {
    }

    /** A place was put somewhere, as fractions of the canvas. */
    public record Moved(int place, At at) {
    }

    /** Lay the graph out afresh. */
    public record Tidy() {
    }

    /** Where something is on the canvas: 0 to 1 from the left and from the top. */
    public record At(float x, float y) {
    }


    /** Lay out {@code graph}, starting from where its places are. {@code key} says which it was, coming back. */
    public record Layout(String key, Graph graph) {
    }

    public static final Topic<Layout> LAYOUT_TOPIC = Topic.edge(Layout.class);

    /** Where {@link Arrange} put each place. */
    public record LaidOut(String key, Map<Integer, At> places) {
        public LaidOut {
            places = Map.copyOf(places);
        }
    }

    public static final Topic<LaidOut> LAID_OUT_TOPIC = Topic.edge(LaidOut.class);

    private BoardMessages() {
    }
}
