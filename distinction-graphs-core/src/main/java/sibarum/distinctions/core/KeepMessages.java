package sibarum.distinctions.core;

import sibarum.atchung.Topic;

import java.util.List;
import java.util.Set;

/** The person's own graphs, between runs: read once as the window opens, and written as they change. */
public final class KeepMessages {

    /** Read what was kept ({@link ReadGraphs}). */
    public record Recall() {
    }

    public static final Topic<Recall> RECALL_TOPIC = Topic.edge(Recall.class);

    /**
     * @param open   the key of what was open last, or empty
     * @param last   the highest number any file is named with, read or not, so that a new one never takes its name
     * @param unread the files that could not be read, which are left as they are
     */
    public record Recalled(String open, List<Sheet> sheets, int last, List<String> unread) {
        public Recalled {
            sheets = List.copyOf(sheets);
            unread = List.copyOf(unread);
        }
    }

    public static final Topic<Recalled> RECALLED_TOPIC = Topic.edge(Recalled.class);

    /**
     * Write these, remove those, and remember what is open ({@link WriteGraphs}). Jobs keep no order, so the explorer
     * asks for the next only when this one's {@link Kept} is back.
     */
    public record Keep(String open, List<Sheet> changed, Set<String> removed) {
        public Keep {
            changed = List.copyOf(changed);
            removed = Set.copyOf(removed);
        }
    }

    public static final Topic<Keep> KEEP_TOPIC = Topic.edge(Keep.class);

    /**
     * @param failed  the keys that were not written
     * @param problem what went wrong, or empty
     */
    public record Kept(Set<String> failed, String problem) {
        public Kept {
            failed = Set.copyOf(failed);
        }
    }

    public static final Topic<Kept> KEPT_TOPIC = Topic.edge(Kept.class);

    private KeepMessages() {
    }
}
