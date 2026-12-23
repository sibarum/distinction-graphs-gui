package sibarum.distinctions.core.graph;

import java.util.List;
import java.util.function.UnaryOperator;

/** Places and the distinctions between them, as {@code Net} has it: a place may be shared, and may close onto itself. */
public record Graph(List<Place> places, List<Distinction> distinctions) {

    public Graph {
        places = List.copyOf(places);
        distinctions = List.copyOf(distinctions);
        for (Distinction d : distinctions) {
            for (int id : d.places()) {
                if (places.stream().noneMatch(p -> p.id() == id)) {
                    throw new IllegalArgumentException("distinction " + d.id() + " names place " + id + ", which is not here");
                }
            }
        }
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
