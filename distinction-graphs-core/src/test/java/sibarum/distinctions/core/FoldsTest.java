package sibarum.distinctions.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FoldsTest {

    private static void is(boolean left, boolean right, Folds f) {
        assertEquals(left + " " + right, f.leftOpen() + " " + f.rightOpen());
    }

    @Test
    void withRoomEachIsAsThePersonWantsIt() {
        is(true, true, Folds.OPEN);
        is(false, true, Folds.OPEN.turnLeft());
        is(true, false, Folds.OPEN.turnRight());
        is(true, true, Folds.OPEN.turnRight().turnRight());
        is(false, false, Folds.OPEN.turnRight().turnLeft());
    }

    /** Never both, each a press away, and folding the one lent gives the other back. */
    @Test
    void withoutItOneIsOpenAtMost() {
        Folds tight = Folds.OPEN.withRoom(false);
        is(false, true, tight);
        is(true, false, tight.turnLeft());
        is(false, true, tight.turnLeft().turnLeft());
        is(false, true, tight.turnLeft().turnRight());
        is(false, false, tight.turnRight());
        is(true, false, tight.turnRight().turnLeft());
        is(false, false, tight.turnRight().turnLeft().turnLeft());
    }

    /** What the person folded stays folded; what folded for want of room does not. */
    @Test
    void whatWasWantedComesBackWithTheRoom() {
        is(true, true, Folds.OPEN.withRoom(false).withRoom(true));
        is(true, true, Folds.OPEN.withRoom(false).turnLeft().withRoom(true));
        is(false, true, Folds.OPEN.turnLeft().withRoom(false).withRoom(true));
        is(true, false, Folds.OPEN.withRoom(false).turnRight().withRoom(true));
    }
}
