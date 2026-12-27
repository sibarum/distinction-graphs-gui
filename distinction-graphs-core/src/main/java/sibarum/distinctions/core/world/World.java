package sibarum.distinctions.core.world;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * A lattice, the kinds of tile there are, the laws between them, and the tile that is at each node.
 */
public record World<N, T>(Lattice<N> lattice, List<T> kinds, List<Law<N, T>> laws, Map<N, T> tiles) {

    public World {
        kinds = List.copyOf(kinds);
        laws = List.copyOf(laws);
        tiles = Map.copyOf(tiles);
    }

    /** A world the laws allow, the same for the same {@code seed}; empty when they allow none. */
    public static <N, T> Optional<World<N, T>> grow(Lattice<N> lattice, List<T> kinds, List<Law<N, T>> laws, long seed) {
        return Known.nothing(lattice, kinds, laws).fill(new Random(seed)).map(t -> new World<>(lattice, kinds, laws, t));
    }

    public T tile(N n) {
        return tiles.get(n);
    }
}
