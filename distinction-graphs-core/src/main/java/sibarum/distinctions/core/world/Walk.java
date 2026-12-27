package sibarum.distinctions.core.world;

import sibarum.distinctions.core.world.Meeting.Met;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A character in a world, after some turns: where it is, what it is, what it left where, and what can be known from all
 * it has met and seen. A turn is one {@link #step}, to a node beside it or to the one it is on, and gives the next one.
 *
 * @param kept  what each node has kept, a meeting at a time, oldest first
 * @param seen  what the edges show now
 * @param known what each node could be, from every meeting and every edge so far
 */
public record Walk<N, C, T, K>(World<N, T> world, Meeting<C, T, K> meeting, N at, C character, Map<N, List<K>> kept,
                               Map<N, K> seen, Known<N, T> known, int turns) {

    /** The first turn: {@code character} lands on {@code at}. */
    public static <N, C, T, K> Walk<N, C, T, K> start(World<N, T> world, Meeting<C, T, K> meeting, N at, C character) {
        return new Walk<>(world, meeting, at, character, Map.of(), Map.of(),
                Known.nothing(world.lattice(), world.kinds(), world.laws()), 0).land(at);
    }

    public boolean over() {
        return meeting.over(character);
    }

    /** Where the next turn may be spent: here, or beside here. Nowhere when it is over. */
    public List<N> moves() {
        if (over()) {
            return List.of();
        }
        List<N> out = new ArrayList<>(List.of(at));
        out.addAll(world.lattice().neighbours(at));
        return out;
    }

    public Walk<N, C, T, K> step(N to) {
        if (!moves().contains(to)) {
            throw new IllegalArgumentException("no turn goes from " + at + " to " + to);
        }
        return land(to);
    }

    public Walk<N, C, T, K> stay() {
        return step(at);
    }

    private Walk<N, C, T, K> land(N n) {
        Met<C, K> met = meeting.meet(character, world.tile(n));
        Known<N, T> now = known.learn(n, t -> meeting.meet(character, t).equals(met));
        Map<N, List<K>> left = new LinkedHashMap<>(kept);
        List<K> here = new ArrayList<>(left.getOrDefault(n, List.of()));
        here.add(met.kept());
        left.put(n, List.copyOf(here));
        Map<N, K> shown = new LinkedHashMap<>();
        if (!meeting.over(met.character())) {
            for (N to : world.lattice().neighbours(n)) {
                K k = meeting.shows(met.character(), world.tile(to));
                shown.put(to, k);
                now = now.learn(to, t -> meeting.shows(met.character(), t).equals(k));
            }
        }
        return new Walk<>(world, meeting, n, met.character(), left, shown, now, turns + 1);
    }
}
