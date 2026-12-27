package sibarum.distinctions.core.world;

import sibarum.distinctions.core.graph.Value;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The first world: every node is a direction, and the character is one with a history.
 *
 * <p><b>A node</b> is the foundation pair {@code {B, -B}}, which closes to 0 by + and to 1 by ×. Every direction answers
 * that, and which one it is is left open. <b>An edge</b> is the pair {@code {BB', B'B}}: 1 by ×, and by + what the two
 * have in common. <b>The law</b> between neighbours is that their colours differ.
 *
 * <p><b>A turn</b> mixes the character with the node it is on. The node keeps the anti-commutator, which is how far they
 * agree, and the character becomes the commutator, which is what depends on order. The squares of the two always add
 * up to what the character was, so its life only goes down, and at 0 it has been absorbed.
 *
 * <p><b>The phase</b> takes the whole product, with the node resting at 1: {@code phase × (1 + B)}. Nothing is taken from it, so no
 * landing is ever forgotten. Commutators do not see that 1, since it commutes with everything, so the life is as it would be
 * without. Nothing in the world answers to the phase yet.
 */
public final class Axes implements Meeting<Being, Quaternion, Value> {

    public static final Axes MEETING = new Axes(Value.ONE);

    /** The directions {@code (±1, ±2, ±2)/3}, with the 1 in any position. */
    public static final List<Quaternion> KINDS = kinds();

    private final Quaternion rest;

    /** @param rest what a node is besides its direction. The more, the less one landing turns the phase; 0 for none */
    public Axes(Value rest) {
        this.rest = Quaternion.of(rest);
    }

    private static List<Quaternion> kinds() {
        List<Quaternion> out = new ArrayList<>();
        for (int one = 0; one < 3; one++) {
            for (int signs = 0; signs < 8; signs++) {
                long[] v = {2, 2, 2};
                v[one] = 1;
                for (int i = 0; i < 3; i++) {
                    v[i] *= (signs >> i & 1) == 0 ? 1 : -1;
                }
                out.add(Quaternion.direction(v[0], v[1], v[2], 3));
            }
        }
        return List.copyOf(out);
    }

    /** Which position the 1 is in: 0, 1 or 2. */
    public static int colour(Quaternion kind) {
        Value third = Value.of(1, 3);
        List<Value> parts = List.of(kind.x(), kind.y(), kind.z());
        for (int i = 0; i < 3; i++) {
            if (parts.get(i).equals(third) || parts.get(i).negated().equals(third)) {
                return i;
            }
        }
        throw new IllegalArgumentException(kind + " is not one of the kinds");
    }

    /** The law of an edge. */
    public static boolean beside(Quaternion a, Quaternion b) {
        return colour(a) != colour(b);
    }

    /** What two directions have in common: 1 when they are the same, 0 at right angles, -1 when opposed. */
    public static Value shared(Quaternion a, Quaternion b) {
        return Pair.mixed(a, b).halfSum().w().negated();
    }

    public static <N> Optional<World<N, Quaternion>> world(Lattice<N> lattice, long seed) {
        return World.grow(lattice, KINDS, Law.beside(lattice, Axes::beside), seed);
    }

    /** A character that starts whole: at right angles to the node it starts on, which so keeps nothing of it. */
    public static <N> Walk<N, Being, Quaternion, Value> start(World<N, Quaternion> world, N at) {
        Quaternion whole = KINDS.stream().filter(k -> shared(k, world.tile(at)).isZero()).findFirst().orElseThrow();
        return Walk.start(world, MEETING, at, Being.fresh(whole));
    }

    @Override
    public Met<Being, Value> meet(Being character, Quaternion tile) {
        Pair both = Pair.mixed(character.life(), tile);
        return new Met<>(new Being(both.halfDifference(), character.phase().times(rest.plus(tile))),
                shared(character.life(), tile));
    }

    @Override
    public Value shows(Being character, Quaternion tile) {
        return shared(character.life(), tile);
    }

    @Override
    public boolean over(Being character) {
        return character.life().isZero();
    }
}
