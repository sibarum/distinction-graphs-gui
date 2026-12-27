package sibarum.algcad;

/** What an automation script calls things. A control a script needs to reach gets its name here. */
final class Landmarks {

    /** A line's field, and its id after this. */
    static final String LINE = "line.";
    /** What is said under a line, and its id. */
    static final String NOTE = "note.";
    /** A number's slider: the line's id, a dot, and which number. */
    static final String NUMBER = "number.";
    /** A button that writes, and what: {@code make.ball}. */
    static final String MAKE = "make.";
    /** A button that does: {@code do.undo}. */
    static final String DO = "do.";
    static final String PICTURE = "picture";
    static final String STATUS = "status";
    static final String STATUS_DRAWN = "status.drawn";
    static final String STATUS_MESSAGE = "status.message";

    private Landmarks() {
    }
}
