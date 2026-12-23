package sibarum.distinctions.core;

import dev.vexelray.runtime.api.Job;
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.BoardMessages.LaidOut;
import sibarum.distinctions.core.BoardMessages.Layout;
import sibarum.distinctions.core.graph.Clear;
import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Place;

import java.util.HashMap;
import java.util.Map;

/**
 * Lays a graph out: wires pull, everything else pushes apart, and the result fills the canvas. It starts from where the
 * places are, so what the person moved together tends to stay together, and one graph always gives one answer.
 */
@Job
public final class Arrange {

    private static final int ROUNDS = 400;
    /** How much wider than tall a canvas usually is. */
    private static final double WIDE = 1.5;
    /** How near the edge a place's middle may be. */
    private static final float EDGE_X = .13f;
    private static final float EDGE_Y = .16f;

    public LaidOut run(Layout l) {
        Graph g = l.graph();
        int places = g.places().size();
        int n = places + g.distinctions().size();
        Map<Integer, Integer> index = new HashMap<>();
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < places; i++) {
            Place p = g.places().get(i);
            index.put(p.id(), i);
            // Two in one spot would have no direction to part in, so each starts a hair from where it is.
            x[i] = p.x() * WIDE + 1e-3 * Math.cos(i * 2.4);
            y[i] = p.y() + 1e-3 * Math.sin(i * 2.4);
        }
        for (int j = 0; j < g.distinctions().size(); j++) {
            Distinction d = g.distinctions().get(j);
            for (int p : d.places()) {
                x[places + j] += x[index.get(p)] / d.places().size();
                y[places + j] += y[index.get(p)] / d.places().size();
            }
            x[places + j] += 1e-3 * Math.cos(j * 1.7 + 1);
            y[places + j] += 1e-3 * Math.sin(j * 1.7 + 1);
        }
        double rest = Math.sqrt(WIDE / Math.max(n, 1)) * .7;
        for (int round = 0; round < ROUNDS; round++) {
            relax(g, index, places, x, y, rest, .1 * (1 - (double) round / ROUNDS));
        }
        Map<Integer, At> out = new HashMap<>();
        for (int i = 0; i < places; i++) {
            out.put(g.places().get(i).id(), new At(fit(x, places, i, EDGE_X), fit(y, places, i, EDGE_Y)));
        }
        // Pulled and pushed into shape, but blind to a wire over a card: that is put right last.
        Graph shaped = new Graph(g.places().stream().map(p -> p.at(out.get(p.id()).x(), out.get(p.id()).y()).placed(false))
                .toList(), g.distinctions());
        Clear.clear(shaped).places().forEach(p -> out.put(p.id(), new At(p.x(), p.y())));
        return new LaidOut(l.key(), out);
    }

    private static void relax(Graph g, Map<Integer, Integer> index, int places, double[] x, double[] y, double rest,
                              double most) {
        int n = x.length;
        double[] dx = new double[n];
        double[] dy = new double[n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double ex = x[i] - x[j];
                double ey = y[i] - y[j];
                double push = rest * rest / Math.max(ex * ex + ey * ey, 1e-6);
                dx[i] += ex * push;
                dy[i] += ey * push;
                dx[j] -= ex * push;
                dy[j] -= ey * push;
            }
        }
        for (int k = 0; k < g.distinctions().size(); k++) {
            int j = places + k;
            for (int p : g.distinctions().get(k).places()) {
                int i = index.get(p);
                double ex = x[i] - x[j];
                double ey = y[i] - y[j];
                double pull = Math.sqrt(ex * ex + ey * ey) / rest;
                dx[i] -= ex * pull;
                dy[i] -= ey * pull;
                dx[j] += ex * pull;
                dy[j] += ey * pull;
            }
        }
        for (int i = 0; i < n; i++) {
            double far = Math.max(Math.sqrt(dx[i] * dx[i] + dy[i] * dy[i]), 1e-9);
            double step = Math.min(far, most) / far;
            x[i] += dx[i] * step;
            y[i] += dy[i] * step;
        }
    }

    /** {@code v[i]} as a fraction of the canvas, with the places' span filling it; the middle when they are in a line. */
    private static float fit(double[] v, int count, int i, float edge) {
        double least = Double.MAX_VALUE;
        double most = -Double.MAX_VALUE;
        for (int k = 0; k < count; k++) {
            least = Math.min(least, v[k]);
            most = Math.max(most, v[k]);
        }
        return most - least < .05 ? .5f : (float) (edge + (1 - 2 * edge) * (v[i] - least) / (most - least));
    }
}
