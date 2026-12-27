package sibarum.distinctions.core.world;

import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Place;
import sibarum.distinctions.core.graph.Solution;
import sibarum.distinctions.core.graph.Solver;
import sibarum.distinctions.core.graph.Value;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * What happens as a {@link Tiling} is filled, giving a small whole number to one open place at a time. Not a test: run its
 * {@code main}, with a size.
 */
final class TilingStudy {

    public static void main(String[] args) {
        int size = Integer.parseInt(args[0]);
        int runs = 0;
        int full = 0;
        int clashed = 0;
        int stuck = 0;
        int cut = 0;
        double given = 0;
        double known = 0;
        double digits = 0;
        long slowest = 0;
        long end = System.nanoTime() + 20_000_000_000L;
        for (int seed = 0; seed < 100 && System.nanoTime() < end; seed++) {
            Random random = new Random(seed);
            Graph g = Tiling.of(size, size, seed).graph();
            int gave = 0;
            while (true) {
                long from = System.nanoTime();
                Solution s = Solver.solve(g, Set.of());
                long took = System.nanoTime() - from;
                slowest = Math.max(slowest, took);
                List<Place> open = g.places().stream().filter(p -> s.value(p.id()).isEmpty()).toList();
                boolean bad = !s.clashes().isEmpty();
                if (bad || !s.beyond().isEmpty() || open.isEmpty() || took > 3_000_000_000L) {
                    runs++;
                    clashed += bad ? 1 : 0;
                    stuck += !bad && !s.beyond().isEmpty() ? 1 : 0;
                    full += !bad && s.beyond().isEmpty() && open.isEmpty() ? 1 : 0;
                    cut += !bad && s.beyond().isEmpty() && !open.isEmpty() ? 1 : 0;
                    given += gave;
                    known += (double) s.found().size() / g.places().size();
                    digits += s.found().values().stream().map(f -> f.value().a().abs().toString().length())
                            .max(Comparator.naturalOrder()).orElse(0);
                    break;
                }
                int to = open.get(random.nextInt(open.size())).id();
                long v = 1 + random.nextInt(9);
                g = g.with(to, p -> p.giving(Optional.of(Value.of(v))));
                gave++;
            }
        }
        System.out.printf(Locale.ROOT, "%d x %d: %d runs | full %d, clash %d, needs two roots %d, too slow %d | given %.1f, "
                        + "known at the end %.0f%%, longest number %.1f digits | slowest read %d ms%n", size, size, runs, full,
                clashed, stuck, cut, given / runs, 100 * known / runs, digits / runs, slowest / 1_000_000);
    }
}
