package sibarum.distinctions.core.world;

import java.util.List;

/**
 * Where the nodes are, and which are beside which. Nothing here says what a node holds.
 *
 * @param <N> what names a node
 */
public interface Lattice<N> {

    /** Every node, in one order that never changes. */
    List<N> nodes();

    /** The nodes beside {@code n}. Being beside goes both ways. */
    List<N> neighbours(N n);
}
