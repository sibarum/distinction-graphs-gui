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
 * @param beyond  distinctions this reading could not work out, by id: they need more than one root
 * @param choices the opened pairs that hold either way round, by distinction: which side is which is for the person
 * @param forced  the opened pairs that hold only the way they are shown, because of something else in the graph
 * @param varying the places whose value changes when some choice is made the other way
 * @param loops   the loops that had to be followed round to say what is here, in the order they were
 * @param whole   whether every way round was tried; when not, a pair not in {@code forced} is only not known to be
 */
public record Solution(Map<Integer, Finding> found, List<Clash> clashes, Set<Integer> beyond, Set<Integer> choices,
                       Set<Integer> forced, Set<Integer> varying, List<Loop> loops, boolean whole) {

    /**
     * A closing that does not hold.
     *
     * @param got    what the sides close to, or empty when the closing is not 0 and a side is, so no other side fits
     * @param wanted what they should; empty when neither is known and no value fits the loop ({@link Loop#fits})
     */
    public record Clash(int distinction, Op op, Optional<Value> got, Optional<Value> wanted) {
    }

    /**
     * A loop, and its code. Followed once round from {@code place}, the sides of {@code distinction} close to one thing and
     * the place they close to is another, and those are the same exactly when {@code c·x² + n·x + k = 0}.
     *
     * @param code {@code [c, n, k]}. Every sign turns if the loop is followed the other way
     * @param fits whether any value does
     * @param off  how far too much the sides close to, when that is the same whatever the place is
     */
    public record Loop(int place, int distinction, Op op, List<Value> code, boolean fits, Optional<Value> off) {

        public Loop {
            code = List.copyOf(code);
        }
    }

    public Solution {
        found = Map.copyOf(found);
        clashes = List.copyOf(clashes);
        beyond = Set.copyOf(beyond);
        choices = Set.copyOf(choices);
        forced = Set.copyOf(forced);
        varying = Set.copyOf(varying);
        loops = List.copyOf(loops);
    }

    public Optional<Value> value(int place) {
        return Optional.ofNullable(found.get(place)).map(Finding::value);
    }

    /** The loop that settled {@code place}, or that nothing fits; empty when none was followed from it. */
    public Optional<Loop> loop(int place) {
        return loops.stream().filter(l -> l.place() == place).findFirst();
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
