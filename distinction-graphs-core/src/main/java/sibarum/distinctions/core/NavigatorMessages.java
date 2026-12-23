package sibarum.distinctions.core;

import sibarum.atchung.Topic;

import java.nio.file.Path;
import java.util.List;

/**
 * The navigator: the path bar and the folder's tree, in {@code -gui}'s {@code Navigator}. Which folder it shows is
 * the {@link Editor}'s call, decided by its {@code go} step on a {@link Go} and told with {@link ShowFolder}; what is in
 * each level a flow asks {@link ListFolder} for and tells the view, since nothing about it needs deciding.
 *
 * <p>Each record sits beside its topic, and the topic is named by the record's type, so a part refers to it by the
 * type alone. Each record crosses as itself (README, <i>Messages</i>).
 */
public final class NavigatorMessages {

    private NavigatorMessages() {
    }

    // ------------------------------------------------------------------ the view and the editor

    /**
     * The path bar was submitted, or the navigator asked to show a folder: what the text names is the editor's call.
     * No topic: a flow in {@code -gui} ({@code NavigatorFlows}) hands it to the editor's {@code go} step.
     */
    public record Go(String text) {
    }

    /** Point the navigator at a folder, or list it again. The editor tells the view. */
    public static final Topic<ShowFolder> SHOW_FOLDER_TOPIC = Topic.edge(ShowFolder.class);

    public record ShowFolder(Path path) {
    }

    // ------------------------------------------------------------------ the tree and its job, through a flow

    /** List one level of the navigator's tree ({@link ListFolder}): the folder shown's, or a folder in it. */
    public static final Topic<Listing> LISTING_TOPIC = Topic.edge(Listing.class);

    /** {@code roots}: the level is the tree's top, the folder shown, rather than a folder opened in it. */
    public record Listing(String tree, Path dir, boolean roots) {
    }

    /** One entry of a level: where it is, what its row says, and whether it opens. */
    public record Item(Path path, String name, boolean folder) {
    }

    public static final Topic<Listed> LISTED_TOPIC = Topic.edge(Listed.class);

    public record Listed(String tree, Path dir, boolean roots, List<Item> items) {
        public Listed {
            items = List.copyOf(items);
        }
    }
}
