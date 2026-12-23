package sibarum.distinctions.core.graph;

import sibarum.distinctions.core.graph.Joined.Role;
import sibarum.distinctions.core.graph.Joined.Use;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Places and the distinctions between them, as {@code Net} has it: a place may be shared, and may close onto itself. What
 * a joined place remembers is only ever of what is still here.
 */
public record Graph(List<Place> places, List<Distinction> distinctions) {

    public Graph {
        distinctions = List.copyOf(distinctions);
        List<Distinction> ds = distinctions;
        places = places.stream().map(p -> p.joined().isEmpty() ? p : p.taking(Joined.within(p.joined(), uses(ds, p.id())))).toList();
        for (Distinction d : distinctions) {
            for (int id : d.places()) {
                if (places.stream().noneMatch(p -> p.id() == id)) {
                    throw new IllegalArgumentException("distinction " + d.id() + " names place " + id + ", which is not here");
                }
            }
        }
    }

    /** Every naming of {@code place}: a distinction may name it more than once. */
    static Set<Use> uses(List<Distinction> distinctions, int place) {
        Set<Use> out = new HashSet<>();
        for (Distinction d : distinctions) {
            for (Role r : Role.values()) {
                if (r.in(d).orElse(-1) == place) {
                    out.add(new Use(d.id(), r));
                }
            }
        }
        return out;
    }

    public Place place(int id) {
        return places.stream().filter(p -> p.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no place " + id));
    }

    public Distinction distinction(int id) {
        return distinctions.stream().filter(d -> d.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no distinction " + id));
    }

    /** This graph with one place changed. */
    public Graph with(int id, UnaryOperator<Place> change) {
        return new Graph(places.stream().map(p -> p.id() == id ? change.apply(p) : p).toList(), distinctions);
    }
}
