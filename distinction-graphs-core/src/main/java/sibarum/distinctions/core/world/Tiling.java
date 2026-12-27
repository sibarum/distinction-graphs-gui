package sibarum.distinctions.core.world;

import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Joined.Role;
import sibarum.distinctions.core.graph.Place;
import sibarum.distinctions.core.world.Grid.At;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * A flat grid that is one distinction graph, with no value given anywhere. <b>A tile is a distinction</b>, and each of its
 * four edges is one of the places it names: a side, the other side, the closing by + or the closing by ×. <b>An edge is a
 * place</b>, shared by the two tiles it is between. All a tile has of its own is which way it is turned.
 *
 * <p>Two of a tile's places give the other two, and one gives nothing, so what is known goes no further than that.
 *
 * @param tiles the distinction at each node
 */
public record Tiling(Graph graph, Map<At, Distinction> tiles) {

    /** The edges of a tile, in the order {@link Grid} has its neighbours. */
    public enum Edge {
        UP(0, 0), DOWN(0, 1), LEFT(1, 0), RIGHT(1, 1);

        private final int direction;
        private final int far;

        Edge(int direction, int far) {
            this.direction = direction;
            this.far = far;
        }
    }

    /** {@code rows} by {@code columns} tiles, each turned one way or another by {@code seed}. */
    public static Tiling of(int rows, int columns, long seed) {
        Random random = new Random(seed);
        Map<List<Object>, Integer> ids = new LinkedHashMap<>();
        Map<At, Distinction> tiles = new LinkedHashMap<>();
        for (At n : Grid.of(rows, columns).nodes()) {
            List<Role> turned = new ArrayList<>(List.of(Role.values()));
            Collections.shuffle(turned, random);
            Map<Role, Integer> at = new LinkedHashMap<>();
            for (Edge e : Edge.values()) {
                // An edge is named by its direction and the tile after it, so both its tiles find the one place.
                List<Object> edge = List.of(e.direction, n.step(e.direction, e.far));
                at.put(turned.get(e.ordinal()), ids.computeIfAbsent(edge, k -> ids.size()));
            }
            tiles.put(n, Distinction.both(tiles.size(), at.get(Role.A), at.get(Role.B), at.get(Role.PLUS), at.get(Role.TIMES)));
        }
        List<Place> places = new ArrayList<>();
        ids.forEach((edge, id) -> {
            List<Integer> at = ((At) edge.get(1)).along();
            boolean across = edge.get(0).equals(0);
            places.add(new Place(id, "", Optional.empty(), (at.get(1) + (across ? 0.5f : 0)) / columns,
                    (at.get(0) + (across ? 0 : 0.5f)) / rows));
        });
        return new Tiling(new Graph(places, List.copyOf(tiles.values())), tiles);
    }
}
