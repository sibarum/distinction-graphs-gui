package sibarum.algcad.core.lang;

import java.util.List;

/**
 * A particle: where it starts, how fast it goes then, and what changes that.
 *
 * @param pull how fast its rate changes along x, y and z. Asked at where it is, with its rate in the first three slots
 */
public record Motion(String name, Place at, Place rate, List<Program> pull) {

    /** Three numbers. */
    public record Place(double x, double y, double z) {
        public static final Place ZERO = new Place(0, 0, 0);
    }

    public Motion {
        pull = List.copyOf(pull);
    }
}
