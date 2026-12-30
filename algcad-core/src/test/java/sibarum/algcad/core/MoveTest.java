package sibarum.algcad.core;

import org.junit.jupiter.api.Test;
import sibarum.algcad.core.Drafter.Sheet;
import sibarum.algcad.core.Drafter.State;
import sibarum.algcad.core.MoveMessages.Nudge;
import sibarum.algcad.core.MoveMessages.Place;
import sibarum.algcad.core.lang.Line;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class MoveTest {

    /** Lines a, b, c and d, which are 1 to 4, on c. */
    private static final State FOUR = State.INITIAL.withSheet(new Sheet(
            List.of(new Line(1, "a"), new Line(2, "b"), new Line(3, "c"), new Line(4, "d")), 3, 1));

    private static String text(State s) {
        return s.sheet().text().replace("\n", "");
    }

    @Test
    void aLineGoesOnePlaceAndThePersonWithIt() {
        State up = Drafter.nudged(FOUR, new Nudge(2, -1));
        assertEquals("bacd", text(up));
        assertEquals(2, up.sheet().current());
        assertEquals("abdc", text(Drafter.nudged(FOUR, new Nudge(3, 1))));
    }

    @Test
    void eachPressIsUndoneByItself() {
        State twice = Drafter.nudged(Drafter.nudged(FOUR, new Nudge(3, -1)), new Nudge(3, -1));
        assertEquals("cabd", text(twice));
        assertEquals(2, twice.past().size());
        assertEquals(FOUR.made() + 2, twice.made(), "and each is read again");
    }

    @Test
    void whatGoesNowhereIsNoChange() {
        assertSame(FOUR, Drafter.nudged(FOUR, new Nudge(1, -1)));
        assertSame(FOUR, Drafter.nudged(FOUR, new Nudge(4, 1)));
        assertSame(FOUR, Drafter.nudged(FOUR, new Nudge(9, 1)), "a line that has gone");
        assertSame(FOUR, Drafter.placed(FOUR, new Place(3, 4)), "where it is already");
        assertSame(FOUR, Drafter.placed(FOUR, new Place(4, Place.LAST)));
        assertSame(FOUR, Drafter.placed(FOUR, new Place(3, 3)));
        assertSame(FOUR, Drafter.placed(FOUR, new Place(9, 1)));
        assertSame(FOUR, Drafter.placed(FOUR, new Place(3, 9)), "before one that has gone");
    }

    @Test
    void aLineIsPutBeforeAnotherOrLast() {
        assertEquals("cabd", text(Drafter.placed(FOUR, new Place(3, 1))));
        assertEquals("bcad", text(Drafter.placed(FOUR, new Place(1, 4))));
        assertEquals(3, Drafter.placed(FOUR, new Place(1, 4)).sheet().current(), "the person stays, until it is let go of");
        assertEquals("bcda", text(Drafter.placed(FOUR, new Place(1, Place.LAST))));
    }

    /** However many lines it passes, and until it is let go of. */
    @Test
    void aDragIsUndoneAsOne() {
        State dragged = Drafter.placed(Drafter.placed(FOUR, new Place(3, 2)), new Place(3, 1));
        assertEquals("cabd", text(dragged));
        assertEquals(List.of(FOUR.sheet()), dragged.past());
        State again = Drafter.placed(Drafter.letGo(dragged, null, null), new Place(3, 2));
        assertEquals("acbd", text(again));
        assertEquals(2, again.past().size());
    }
}
