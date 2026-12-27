package sibarum.distinctions.core.world;

/**
 * The action between the character and the node it is on, taken every turn, and what an edge shows of a node beside.
 *
 * @param <C> what the character is
 * @param <T> a tile
 * @param <K> what a node keeps of a meeting
 */
public interface Meeting<C, T, K> {

    /** What a meeting leaves: the character after it, and what the node keeps. */
    record Met<C, K>(C character, K kept) {
    }

    Met<C, K> meet(C character, T tile);

    /** What {@code character} sees of a node beside it that holds {@code tile}. */
    K shows(C character, T tile);

    /** Whether nothing is left of {@code character}. */
    boolean over(C character);
}
