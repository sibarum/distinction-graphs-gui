package sibarum.distinctions.core;

/** What the person is looking at: a place, a distinction, or nothing. */
public record Picked(Kind kind, int id) {

    public enum Kind { NOTHING, PLACE, DISTINCTION }

    public static final Picked NOTHING = new Picked(Kind.NOTHING, -1);

    public static Picked place(int id) {
        return new Picked(Kind.PLACE, id);
    }

    public static Picked distinction(int id) {
        return new Picked(Kind.DISTINCTION, id);
    }

    public boolean isPlace() {
        return kind == Kind.PLACE;
    }

    public boolean isDistinction() {
        return kind == Kind.DISTINCTION;
    }
}
