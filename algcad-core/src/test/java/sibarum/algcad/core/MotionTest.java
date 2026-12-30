package sibarum.algcad.core;

import org.junit.jupiter.api.Test;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Program;
import sibarum.algcad.core.lang.Reader;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Reading.Kind;
import sibarum.algcad.core.lang.Signs;
import sibarum.algcad.core.lang.Track;
import sibarum.algcad.core.lang.Turnable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fields, and a particle that feels one, checked against motions that have a formula. */
class MotionTest {

    private static Reading read(String... lines) {
        return Reader.read(IntStream.range(0, lines.length).mapToObj(i -> new Line(i + 1, lines[i])).toList());
    }

    private static Reading good(String... lines) {
        Reading r = read(lines);
        assertTrue(r.notes().values().stream().noneMatch(Reading.Note::alert), r.notes().toString());
        return r;
    }

    private static Track track(String... lines) {
        return Track.of(good(lines).motion().orElseThrow());
    }

    private static String alert(int line, String... lines) {
        Reading.Note n = read(lines).notes().get(line);
        assertTrue(n != null && n.alert(), "line " + line + " says nothing is wrong");
        return n.text();
    }

    private static final String[] RING = {
            "f = (√(x² + y²) - 1)² + z²", "a: f ≤ 1/16", "q.x = (7/5, 0, 1/6), q.x' = (0, 3/5, 1/8), at t = 0",
            "q.x'' = -∇f(q.x) + …"};

    @Test
    void aFieldHasAWallAndIsFelt() {
        Reading r = good(RING);
        assertEquals(List.of(Kind.FIELD, Kind.SHAPE, Kind.PARTICLE, Kind.PARTICLE), IntStream.rangeClosed(1, 4).mapToObj(r.kinds()::get).toList());
        assertEquals(List.of("a"), r.drawn());
        Program p = r.program().orElseThrow();
        assertEquals(0, p.at(1.25, 0, 0, p.room()), 1e-9);
        assertTrue(p.at(1, 0, 0, p.room()) < 0);
        assertEquals("q", r.motion().orElseThrow().name());
        // Written as a function of the point it is the same shape.
        assertEquals(p.shape(), good("f(x, y, z): (√(x² + y²) - 1)² + z²", "a: f(x, y, z) ≤ 1/16").program().orElseThrow().shape());
    }

    /** Nothing takes energy from it, so what it has at the start it has at the end. */
    @Test
    void energyIsKept() {
        Track t = track(RING);
        assertEquals(60, t.seconds());
        double before = energy(t, 0);
        for (double at = 1; at < 59; at += .5) {
            assertEquals(before, energy(t, at), before * .002, "at " + at);
        }
    }

    private static double energy(Track t, double at) {
        double h = 1.0 / 60;
        double sum = 0;
        for (int a = 0; a < 3; a++) {
            double v = at == 0 ? new double[] {0, .6, .125}[a] : (t.at(at + h, a) - t.at(at - h, a)) / (2 * h);
            sum += v * v / 2;
        }
        double ring = Math.hypot(t.at(at, 0), t.at(at, 1)) - 1;
        return sum + ring * ring + t.at(at, 2) * t.at(at, 2);
    }

    /** x'' = -x is a cosine. */
    @Test
    void aSpringSwings() {
        Track t = track("f = 1/2 (x² + y² + z²)", "q.x = (1, 0, 0), q.x' = (0, 1/2, 0), at t = 0", "q.x'' = -∇f(q.x)");
        for (double at = 0; at < 60; at += .37) {
            assertEquals(Math.cos(at), t.at(at, 0), 1e-3);
            assertEquals(Math.sin(at) / 2, t.at(at, 1), 1e-3);
        }
    }

    /** With drag alone it slows as e^-kt. */
    @Test
    void itFeelsItsOwnRateAndNumbersByName() {
        Track t = track("k = 1/2", "q.x = (0, 0, 0), q.x' = (1, 0, 0), at t = 0", "q.x'' = -k q.x' + …");
        assertEquals((1 - Math.exp(-1)) / .5, t.at(2, 0), 1e-3);
    }

    /** Each line adds its part, wherever the … is in it, and their order is no matter. */
    @Test
    void openLinesAdd() {
        String start = "q.x = (0, 0, 1), q.x' = (0, 0, 0), at t = 0";
        double fallen = track(start, "q.x'' = (0, 0, -1) + …", "q.x'' = … + (0, 0, -1/2)", "q.x'' = … - (1, 0, 0)").at(1, 2);
        assertEquals(1 - .75, fallen, 1e-4);
        assertEquals(fallen, track("q.x'' = … - (1, 0, 0)", "q.x'' = (0, 0, -3/2) + …", start).at(1, 2), 1e-6);
        Program one = good("f = x² + …", "f = y² + z² + …", "a: f ≤ 1").program().orElseThrow();
        assertEquals(0, one.at(0, 0, 1, one.room()), 1e-9);
        // The same line twice adds twice.
        assertEquals(-1, track("q.x = (0, 0, 0), q.x' = (0, 0, 0), at t = 0", "q.x'' = (0, 0, -1) + …", "q.x'' = (0, 0, -1) + …").at(1, 2), 1e-4);
    }

    @Test
    void aClosedLineClashes() {
        assertTrue(alert(1, "f = x²", "f = y² + …", "a: f ≤ 1").startsWith("this gives all of f"));
        assertTrue(alert(3, "q.x = (0, 0, 0), q.x' = (0, 0, 0), at t = 0", "q.x'' = (0, 0, 1) + …", "q.x'' = (0, 0, 1)").startsWith("this gives all of q.x''"));
    }

    @Test
    void aParticleAloneIsStillSeen() {
        Reading r = good("q.x ∈ ℝ³", "q.x = (1, 0, 0), at t = 0");
        assertEquals(Program.NOTHING, r.program().orElseThrow());
        assertEquals(1, Track.of(r.motion().orElseThrow()).at(30, 0));
    }

    @Test
    void whatIsWrongIsSaid() {
        String start = "q.x = (1, 0, 0), q.x' = (0, 1, 0), at t = 0";
        assertTrue(alert(1, "q.x'' = (0, 0, 1)").startsWith("nothing says where q starts"));
        assertEquals("no field is called f", alert(2, start, "q.x'' = -∇f(q.x)"));
        assertEquals("q.x'' has three parts, and this is one number", alert(3, "f = x²", start, "q.x'' = f(q.x)"));
        assertEquals("one number cannot be added to three", alert(2, start, "q.x'' = q.x + 1"));
        assertTrue(alert(2, start, "p.x = (0, 0, 0), at t = 0").startsWith("one particle at a time"));
        assertTrue(alert(1, "q.R = (0, 0, 0), at t = 0").startsWith("so far a particle has only a place"));
        assertTrue(alert(1, "q.x = (0, 0, 0)").startsWith("so far only q.x'' has a rule"));
        assertTrue(alert(1, "f = 2 · …").startsWith("… can only be added to"));
        assertTrue(alert(1, "f = x + k").startsWith("nothing says yet what k is"));
        assertEquals("it is made of itself", alert(1, "f = x + f"));
    }

    /** One thrown at a place without end stops where it was last known. */
    @Test
    void itIsFollowedAsFarAsItGoes() {
        Track t = track("f = -1/100 / √(x² + y² + z²)", "q.x = (1, 0, 0), q.x' = (0, 0, 0), at t = 0", "q.x'' = 100 q.x + …", "q.x'' = -∇f(q.x) + …");
        assertTrue(t.seconds() < 3, "" + t.seconds());
        assertTrue(Float.isFinite(t.at(100, 0)));
    }

    /** A number turned gives another path, and never another shader. */
    @Test
    void aTurnedNumberIsAnotherPathAndTheSameShape() {
        String[] other = RING.clone();
        other[0] = "f = (√(x² + y²) - 11/10)² + z²";
        assertEquals(good(RING).program().orElseThrow().shape(), good(other).program().orElseThrow().shape());
        assertFalse(track(RING).equals(track(other)));
        List<String> numbers = new ArrayList<>();
        for (Turnable n : Turnable.in(RING[2])) {
            numbers.add(n.text());
            assertTrue(n.below());
        }
        assertEquals(List.of("7/5", "0", "1/6", "0", "3/5", "1/8"), numbers, "and not the 0 of the time");
        assertEquals("q.x = (7/5, -1/2, 1/6), at t = 0", Turnable.in("q.x = (7/5, 0, 1/6), at t = 0").get(1).turned("q.x = (7/5, 0, 1/6), at t = 0", 1, .25));
    }

    @Test
    void theSignsAreTyped() {
        assertEquals("q.x'' = -∇f(q.x) + …", Signs.typed("q.x'' = -\\gradf(q.x) + ...", 3).text());
        assertEquals("q.x ∈ ℝ³", Signs.typed("q.x \\in \\R^3", 3).text());
    }
}
