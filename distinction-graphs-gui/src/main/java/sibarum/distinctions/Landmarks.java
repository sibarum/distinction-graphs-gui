package sibarum.distinctions;

import sibarum.distinctions.core.Picked;

/**
 * Every name an automation script may write down, in one place. A landmark is a published contract: renaming one breaks
 * a script somebody else wrote, so it is a constant here and never a literal in the view. A widget's name on the bus is
 * the same word, so {@code main.<landmark>} is where a flow hears it.
 */
final class Landmarks {

    /** The canvas, and what is on it: {@code place.golden-3}, {@code distinction.golden-0}. */
    static final String CANVAS = "canvas";
    static final String PLACE = "place.";
    static final String DISTINCTION = "distinction.";

    /** The graph's name and what it shows, over the canvas; and what lays it out afresh. */
    static final String NAME = "graph.name";
    static final String ABOUT = "graph.about";
    static final String TIDY = "tidy";

    /** One for each graph there is to open, an example or the person's own: {@code example.golden}, {@code example.mine-1}. */
    static final String EXAMPLE = "example.";

    /** What is picked: its name, how it stands, the value to give it, and how its value was reached. */
    static final String PICKED = "picked";
    static final String STANDING = "picked.standing";
    static final String VALUE = "picked.value";
    /** What the picked place is called, or the graph when no place is picked. */
    static final String CALLED = "picked.name";

    /** A command's button: {@code do.exchange}, {@code do.open-plus} ({@link Intent.Command#landmark}). */
    static final String DO = "do.";
    /** What a graph just begun offers on its canvas: the same as the commands of those names, and the value field. */
    static final String FIRST = "first.";
    static final String FIRST_VALUE = "begin.value";
    static final String HISTORY = "history.";
    /** Back and forth, through the window's history. */
    static final String UNDO = "history.undo";
    static final String REDO = "history.redo";

    /** What folds and opens each side panel. */
    static final String FOLD = "fold.";
    static final String FOLD_LEFT = FOLD + "left";
    static final String FOLD_RIGHT = FOLD + "right";

    static final String STEPS = "picked.steps";

    /** The status line, and its two slots. */
    static final String STATUS = "status";
    static final String STATUS_SUMMARY = "status.summary";
    static final String STATUS_MESSAGE = "status.message";

    static String place(String key, int id) {
        return PLACE + key + "-" + id;
    }

    static String distinction(String key, int id) {
        return DISTINCTION + key + "-" + id;
    }

    static String of(String key, Picked what) {
        return what.isPlace() ? place(key, what.id()) : distinction(key, what.id());
    }

    private Landmarks() {
    }
}
