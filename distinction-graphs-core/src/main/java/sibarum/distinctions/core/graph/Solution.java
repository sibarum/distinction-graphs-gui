package sibarum.distinctions.core.graph;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a graph says when it is read with the values it was given.
 *
 * @param found   the value at each place that has one, and why; a place not here is open
 * @param clashes closings that do not hold: the values given cannot all be so
 * @param beyond  distinctions this reading could not work out, by id: they need two different roots at once
 * @param choices the opened pairs that hold either way round, by distinction: which side is which is for the person
 * @param forced  the opened pairs that hold only the way they are shown, because of something else in the graph
 * @param varying the places whose value changes when some choice is made the other way
 * @param whole   whether every way round was tried; when not, a pair not in {@code forced} is only not known to be
 */
public record Solution(Map<Integer, Finding> found, List<Clash> clashes, Set<Integer> beyond, Set<Integer> choices,
                       Set<Integer> forced, Set<Integer> varying, boolean whole) {

    /**
     * A closing that does not hold.
     *
     * @param got what the sides close to, or empty when the closing is not 0 and a side is, so no other side fits
     */
    public record Clash(int distinction, Op op, Optional<Value> got, Value wanted) {
    }

    public Solution {
        found = Map.copyOf(found);
        clashes = List.copyOf(clashes);
        beyond = Set.copyOf(beyond);
        choices = Set.copyOf(choices);
        forced = Set.copyOf(forced);
        varying = Set.copyOf(varying);
    }

    public Optional<Value> value(int place) {
        return Optional.ofNullable(found.get(place)).map(Finding::value);
    }

    /** Everything {@code place}'s value rests on: the places it was read from, all the way back to what was given. */
    public Set<Integer> restsOn(int place) {
        Set<Integer> out = new LinkedHashSet<>();
        Deque<Integer> next = new ArrayDeque<>(List.of(place));
        while (!next.isEmpty()) {
            Finding f = found.get(next.remove());
            if (f != null) {
                f.from().stream().filter(out::add).forEach(next::add);
            }
        }
        return out;
    }
}
