package sibarum.distinctions.core.world;

import sibarum.distinctions.core.graph.Value;
import sibarum.distinctions.core.world.Grid.At;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * How far different walkers get in {@link Axes}, over many worlds. Not a test: run its {@code main}, or with {@code phase} for that part alone. What it said last is
 * in {@code docs/lattice.md}. A walker ends by being absorbed, by falling under a hundredth of its squared length, or by
 * having no new node beside it.
 */
final class WalkStudy {

    private static final int WORLDS = 400;
    private static final Grid BOARD = Grid.of(15, 15);

    private enum Walker { CARELESS, LOOKS, WAITS }

    private static double about(Value v) {
        return new BigDecimal(v.a()).divide(new BigDecimal(v.c()), MathContext.DECIMAL64).doubleValue();
    }

    private static List<At> fresh(Walk<At, Being, Quaternion, Value> w) {
        return BOARD.neighbours(w.at()).stream().filter(n -> !w.kept().containsKey(n)).toList();
    }

    private static double cost(Walk<At, Being, Quaternion, Value> w, At n) {
        return Math.abs(about(w.seen().get(n)));
    }

    private static At safest(Walk<At, Being, Quaternion, Value> w) {
        return fresh(w).stream().min(Comparator.comparingDouble(n -> cost(w, n))).orElseThrow();
    }

    public static void main(String[] args) {
        if (List.of(args).contains("phase")) {
            phase();
            return;
        }
        for (Walker walker : Walker.values()) {
            int absorbed = 0;
            int faded = 0;
            int boxed = 0;
            List<Integer> nodes = new ArrayList<>();
            double atTen = 0;
            for (int seed = 0; seed < WORLDS; seed++) {
                Random random = new Random(seed);
                Walk<At, Being, Quaternion, Value> w =
                        Axes.start(Axes.world(BOARD, seed).orElseThrow(), BOARD.centre());
                double ten = 0;
                while (true) {
                    if (w.kept().size() == 11) {
                        ten = about(w.character().life().square());
                    }
                    if (w.over()) {
                        absorbed++;
                        break;
                    }
                    if (about(w.character().life().square()) < 0.01) {
                        faded++;
                        break;
                    }
                    if (fresh(w).isEmpty()) {
                        boxed++;
                        break;
                    }
                    if (walker == Walker.WAITS && cost(w, safest(w)) > 0) {
                        Walk<At, Being, Quaternion, Value> later = w.stay();
                        // Both views have now been seen, so going back to the first is one more turn and no guess.
                        w = cost(later, safest(later)) <= cost(w, safest(w)) ? later : later.stay();
                    }
                    w = w.step(walker == Walker.CARELESS ? fresh(w).get(random.nextInt(fresh(w).size())) : safest(w));
                }
                nodes.add(w.kept().size() - 1);
                atTen += ten;
            }
            nodes.sort(null);
            System.out.printf(Locale.ROOT, "%-8s new nodes: median %d, mean %.1f, most %d | left after ten %.1f%% | "
                            + "absorbed %d, faded %d, boxed in %d%n", walker, nodes.get(WORLDS / 2),
                    nodes.stream().mapToInt(i -> i).average().orElse(0), nodes.get(WORLDS - 1),
                    100 * atTen / WORLDS, absorbed, faded, boxed);
        }
        alike();
    }

    /** How alike two characters are in direction, 0 to 1, by what their histories have in common. */
    private static void alike() {
        Random random = new Random(1);
        for (int same : new int[] {0, 1, 2, 4, 8}) {
            double sum = 0;
            int count = 0;
            for (int i = 0; i < 4000; i++) {
                Quaternion c = Axes.KINDS.get(random.nextInt(24));
                Quaternion d = c;
                for (int n = 0; n < 10 + same; n++) {
                    Quaternion t = Axes.KINDS.get(random.nextInt(24));
                    c = Axes.MEETING.meet(Being.fresh(c), t).character().life();
                    d = Axes.MEETING.meet(Being.fresh(d), n < 10 ? Axes.KINDS.get(random.nextInt(24)) : t).character().life();
                }
                if (!c.isZero() && !d.isZero()) {
                    double dot = about(Axes.shared(c, d));
                    sum += dot * dot / about(c.square()) / about(d.square());
                    count++;
                }
            }
            System.out.printf(Locale.ROOT, "ten different landings, then %d the same: alike %.2f%n", same, sum / count);
        }
        for (int since : new int[] {0, 1, 2, 4, 8}) {
            double sum = 0;
            int count = 0;
            for (int i = 0; i < 4000; i++) {
                Quaternion c = Axes.KINDS.get(random.nextInt(24));
                Quaternion d = c;
                for (int n = 0; n < 11 + since; n++) {
                    Quaternion t = Axes.KINDS.get(random.nextInt(24));
                    c = Axes.MEETING.meet(Being.fresh(c), t).character().life();
                    d = Axes.MEETING.meet(Being.fresh(d), n == 10 ? Axes.KINDS.get(random.nextInt(24)) : t).character().life();
                }
                if (!c.isZero() && !d.isZero()) {
                    double dot = about(Axes.shared(c, d));
                    sum += dot * dot / about(c.square()) / about(d.square());
                    count++;
                }
            }
            System.out.printf(Locale.ROOT, "one landing different, %d turns ago: alike %.2f%n", since, sum / count);
        }
    }

    /** What the phase remembers of one landing that was different, {@code since} turns ago, by what nodes rest at. */
    private static void phase() {
        for (int rest : new int[] {0, 1, 2, 4}) {
            Axes axes = new Axes(Value.of(rest));
            for (int since : new int[] {-1, 0, 8, 30}) {
                Random random = new Random(1);
                double sum = 0;
                for (int i = 0; i < 1500; i++) {
                    Being c = Being.fresh(Axes.KINDS.get(0));
                    Being d = c;
                    for (int n = 0; n < (since < 0 ? 10 : 6 + since); n++) {
                        Quaternion t = Axes.KINDS.get(random.nextInt(24));
                        c = axes.meet(c, t).character();
                        d = axes.meet(d, since < 0 || n == 5 ? Axes.KINDS.get(random.nextInt(24)) : t).character();
                    }
                    sum += about(c.alike(d));
                }
                System.out.printf(Locale.ROOT, "rest %d, %s: alike %.3f%n", rest,
                        since < 0 ? "ten landings, all different" : "one different, " + since + " turns ago", sum / 1500);
            }
        }
    }
}
