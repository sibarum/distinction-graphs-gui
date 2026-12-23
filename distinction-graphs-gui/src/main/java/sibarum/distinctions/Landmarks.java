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

    /** One for each example: {@code example.golden}. */
    static final String EXAMPLE = "example.";

    /** What is picked: its name, how it stands, the value to give it, and how its value was reached. */
    static final String PICKED = "picked";
    static final String STANDING = "picked.standing";
    static final String VALUE = "picked.value";
    static final String LET_GO = "picked.let-go";
    static final String EXCHANGE = "picked.exchange";
    static final String STEPS = "picked.steps";

    /** The status line, and its two slots. */
    static final String STATUS = "status";
    static final String STATUS_SUMMARY = "status.summary";
    static final String STATUS_MESSAGE = "status.message";

    static String place(String example, int id) {
        return PLACE + example + "-" + id;
    }

    static String distinction(String example, int id) {
        return DISTINCTION + example + "-" + id;
    }

    static String of(String example, Picked what) {
        return what.isPlace() ? place(example, what.id()) : distinction(example, what.id());
    }

    private Landmarks() {
    }
}
