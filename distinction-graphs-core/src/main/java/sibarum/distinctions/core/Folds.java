package sibarum.distinctions.core;

/**
 * Which of the two side panels are open. When there is room they are as the person wants them. When there is room for
 * one, the left folds by itself, and opening it folds the right for as long as it is open, so that the graph between
 * them keeps its room. What the person wants comes back as the room does.
 *
 * @param left   whether the person wants the left open, when there is room
 * @param right  the same for the right
 * @param room   whether there is room for both
 * @param lent   whether the left is open though there is only room for one
 */
public record Folds(boolean left, boolean right, boolean room, boolean lent) {

    public static final Folds OPEN = new Folds(true, true, true, false);

    public boolean leftOpen() {
        return room ? left : lent;
    }

    public boolean rightOpen() {
        return right && !lent;
    }

    /** The left panel's button. */
    public Folds turnLeft() {
        return room ? new Folds(!left, right, true, false) : new Folds(left, right, false, !lent);
    }

    /** The right panel's button. */
    public Folds turnRight() {
        return new Folds(left, !rightOpen(), room, false);
    }

    /** There is room for both now, or no longer is. */
    public Folds withRoom(boolean both) {
        return both == room ? this : new Folds(left, right, both, false);
    }
}
