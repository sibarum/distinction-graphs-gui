package sibarum.distinctions.core;

import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Graph;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One graph with its name: an example, or one of the person's own.
 *
 * @param key       stable: a control's address and a file's name end in it
 * @param about     what it shows, in a sentence or two; empty when nobody said
 * @param exchanged the opened pairs wanted the other way round, by distinction
 */
public record Sheet(String key, String name, String about, Graph graph, Set<Integer> exchanged) {

    /** What the key of the person's own begins with; a number follows. */
    static final String MINE = "mine-";

    public Sheet {
        Set<Integer> here = graph.distinctions().stream().map(Distinction::id).collect(Collectors.toSet());
        Set<Integer> kept = new HashSet<>(exchanged);
        kept.retainAll(here);
        exchanged = Set.copyOf(kept);
    }

    /** Whether it is the person's own, which is kept; an example is only ever looked at. */
    public boolean mine() {
        return key.startsWith(MINE);
    }

    Sheet withGraph(Graph g) {
        return new Sheet(key, name, about, g, exchanged);
    }

    Sheet withExchanged(Set<Integer> next) {
        return new Sheet(key, name, about, graph, next);
    }

    Sheet named(String next) {
        return new Sheet(key, next, about, graph, exchanged);
    }

    Sheet keyed(String next) {
        return new Sheet(next, name, about, graph, exchanged);
    }
}
