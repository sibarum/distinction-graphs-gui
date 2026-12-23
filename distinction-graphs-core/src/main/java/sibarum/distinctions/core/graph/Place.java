package sibarum.distinctions.core.graph;

import java.util.List;
import java.util.Optional;

/**
 * Somewhere a value can be: a side of a distinction, or what one closes to, or both for several at once. Two
 * distinctions are connected exactly when they name one place.
 *
 * @param id    stable for as long as the graph is
 * @param label what the person calls it
 * @param given the value the person specified, or empty when it is for the graph to say
 * @param x     where it is drawn, from 0 at the left to 1
 * @param y     from 0 at the top to 1
 * @param placed whether the person put it there, so that nothing but the person moves it
 * @param joined the places made one with this, the last to be last
 */
public record Place(int id, String label, Optional<Value> given, float x, float y, boolean placed,
                    List<Joined> joined) {

    public Place {
        joined = List.copyOf(joined);
    }

    /** One that nothing was joined with. */
    public Place(int id, String label, Optional<Value> given, float x, float y, boolean placed) {
        this(id, label, given, x, y, placed, List.of());
    }

    /** One the person has not placed. */
    public Place(int id, String label, Optional<Value> given, float x, float y) {
        this(id, label, given, x, y, false);
    }

    public Place giving(Optional<Value> value) {
        return new Place(id, label, value, x, y, placed, joined);
    }

    public Place called(String name) {
        return new Place(id, name, given, x, y, placed, joined);
    }

    public Place at(float x, float y) {
        return new Place(id, label, given, x, y, placed, joined);
    }

    /** This, put by the person where it is, or for the layout to move again. */
    public Place placed(boolean byHand) {
        return new Place(id, label, given, x, y, byHand, joined);
    }

    /** This, having taken in {@code all}. */
    public Place taking(List<Joined> all) {
        return new Place(id, label, given, x, y, placed, all);
    }
}
