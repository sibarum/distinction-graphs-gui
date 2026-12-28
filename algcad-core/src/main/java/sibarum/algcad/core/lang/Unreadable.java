package sibarum.algcad.core.lang;

/** A line cannot be read, and why, as a person would want to be told. Never leaves this package. */
final class Unreadable extends RuntimeException {
    private static final long serialVersionUID = 1L;

    Unreadable(String why) {
        super(why, null, false, false);
    }
}
