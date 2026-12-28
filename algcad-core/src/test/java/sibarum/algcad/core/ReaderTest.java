package sibarum.algcad.core;

import org.junit.jupiter.api.Test;
import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Line;
import sibarum.algcad.core.lang.Program;
import sibarum.algcad.core.lang.Reader;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Signs;
import sibarum.algcad.core.lang.Turnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What lines say, checked against distances and volumes worked out by hand. */
class ReaderTest {

    private static Reading read(String... lines) {
        List<Line> all = new ArrayList<>();
        for (String text : lines) {
            all.add(new Line(all.size() + 1, text));
        }
        return Reader.read(all);
    }

    private static double at(Reading r, double x, double y, double z) {
        Program p = r.program().orElseThrow(() -> new AssertionError("nothing drawn: " + r.notes()));
        return p.at(x, y, z, p.room());
    }

    private static double volume(String... lines) {
        Reading r = read(lines);
        assertEquals(Map.of(), r.notes().entrySet().stream().filter(e -> e.getValue().alert())
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, e -> e.getValue().text())));
        return Extent.of(r.program().orElseThrow()).volume();
    }

    @Test
    void theHollowBallIsReadWholeAndItsVolumeIsRight() {
        List<Line> lines = new ArrayList<>();
        for (String text : Drafter.HOLLOW_BALL.split("\n")) {
            lines.add(new Line(lines.size() + 1, text));
        }
        DraftMessages.Studied s = new Study().run(new DraftMessages.Read(1, lines));
        assertEquals(List.of("s"), s.reading().drawn());
        assertTrue(s.reading().notes().values().stream().noneMatch(Reading.Note::alert), s.reading().notes().toString());
        assertEquals("r = 2/5 ≈ 0.4", s.reading().notes().get(5).text());
        // 20 million random points said 0.6018, give or take 0.0005.
        assertEquals(.6018, Double.parseDouble(s.reading().notes().get(8).text().substring(2)), .003);
        assertEquals(1, s.extent().radius(), .55);
    }

    /** The distance is the hand's at the wall, below zero inside, and never says a wall is further than it is. */
    @Test
    void aBallsDistanceIsSafe() {
        Reading r = read("a: x² + y² + z² ≤ 1");
        assertEquals(0, at(r, 1, 0, 0), 1e-9);
        assertTrue(at(r, .5, 0, 0) < 0);
        for (double x = 1; x < 5; x += .1) {
            assertTrue(at(r, x, 0, 0) <= x - 1 + 1e-9);
        }
        assertEquals(.01, at(r, 1.01, 0, 0), 1e-3);
    }

    @Test
    void everyButtonMakesTheShapeItNames() {
        String[] first = {"b: x² + y² + z² ≤ 1/2", "a: x² ≤ 1/4 ∩ y² ≤ 1/4 ∩ z² ≤ 1/4"};
        Map<Making, Double> known = Map.of(Making.BALL, 4 * Math.PI / 3, Making.BOX, Math.pow(2, 1.5),
                Making.CYLINDER, Math.PI / 2, Making.CONE, Math.PI / 12, Making.RING, 2 * Math.PI * Math.PI / 16,
                Making.SCALE, 27 / 64.0, Making.MOVE, 1.0, Making.TURN, 1.0);
        for (Making m : Making.values()) {
            String line = m.line(List.of(new Line(1, first[0]), new Line(2, first[1])), "a", "b");
            assertTrue(line.startsWith("c"), line);
            double v = m.takes == 0 ? volume(line) : m.takes == 1 ? volume(first[1], line) : volume(first[0], first[1], line);
            assertTrue(v > 0, m + " is empty");
            if (known.containsKey(m)) {
                assertEquals(known.get(m), v, known.get(m) * .01, m.toString());
            }
        }
    }

    @Test
    void movingAndTurningGoTheWayTheySay() {
        String box = "a: 0 ≤ x ≤ 2 ∩ -1/4 ≤ y ≤ 1/4 ∩ -1/8 ≤ z ≤ 1/8";
        assertTrue(at(read(box, "b = move(a, 0, 3, -1)"), 1, 3, -1) < 0);
        assertTrue(at(read(box, "b = turn(a, z, 1/4)"), 0, 1, 0) < 0, "x turns to y about z");
        assertTrue(at(read(box, "b = turn(a, y, 1/4)"), 0, 0, -1) < 0, "z turns to x about y, so x to -z");
        assertTrue(at(read("a: 0 ≤ y ≤ 2 ∩ x² ≤ 1/16 ∩ z² ≤ 1/16", "b = turn(a, x, 1/4)"), 0, 0, 1) < 0, "y turns to z about x");
    }

    @Test
    void theLedgerSettlesWhatTheLinesOnlyImply() {
        Reading r = read("a: x² + y² + z² ≤ r²", "d + r = 1", "d = 1/4");
        assertEquals(0, at(r, .75, 0, 0), 1e-9);
        Reading clash = read("r = 2", "r = 3", "a: x² + y² + z² ≤ r²");
        assertTrue(clash.notes().get(2).alert());
        assertEquals(0, at(clash, 2, 0, 0), 1e-9, "the line before stands");
        assertEquals("= 9", read("t = 3", "t^2").notes().get(2).text());
    }

    @Test
    void aLineThatCannotBeReadSaysWhyAndTheRestIsDrawn() {
        Reading r = read("a: x² + y² + z² ≤ 1", "b: x² + ≤ 2", "c = a ∪ q", "d: x² + p² ≤ 1", "e: x ≤ 1 $", "f = f ∪ a", "h: x + 1", "w: z² ≤ 1");
        for (int bad = 2; bad <= 7; bad++) {
            assertTrue(r.notes().containsKey(bad) && r.notes().get(bad).alert(), "line " + bad + ": " + r.notes());
            assertFalse(r.notes().get(bad).text().isBlank());
        }
        assertEquals(List.of("w"), r.drawn(), "and not the parts of what is half written");
    }

    @Test
    void wordsAreReadAsTheLedgerReadsThem() {
        assertEquals(at(read("a: sin x cos y ≤ 0"), .3, .4, 0), at(read("a: sin(x) * cos(y) <= 0"), .3, .4, 0), 1e-12);
        assertEquals(0, at(read("a: x ≤ 6/2/3"), 1, 0, 0), 1e-9);
        assertEquals(0, at(read("a: x ≤ 2^2/5"), .8, 0, 0), 1e-9);
        assertEquals(0, at(read("a: 2 x ≤ 1"), .5, 0, 0), 1e-9);
        assertEquals(0, at(read("a: (x + 1)² ≤ 4"), 1, 0, 0), 1e-9);
        assertTrue(at(read("a: (x ≤ 1 ∪ y ≤ 1) ∩ z ≤ 1"), 5, 0, 0) < 0);
    }

    /** Buttons call shapes a, b and c, and those are what a person calls a function's parameters too. */
    @Test
    void aParameterIsItsOwnWhateverAShapeIsCalled() {
        Reading r = read("g(a, b): a + 2 b", "b: g(x, y) ≤ 3", "a: g(y, z) ≤ 3", "s = a ∩ b");
        assertTrue(r.notes().values().stream().noneMatch(Reading.Note::alert), r.notes().toString());
        assertEquals(List.of("s"), r.drawn());
        assertEquals(0, at(r, 1, 1, 0), 1e-9);
        assertTrue(read("g(u): u b", "b: x ≤ 1").notes().get(1).alert(), "a shape is still not a number");
    }

    /** Turning a number is a table write: the shader is the same one. */
    @Test
    void aTurnedNumberIsTheSameShape() {
        Program before = read("r = 2/5", "b: x² + y² + z² ≤ r² ∩ z ≤ 1/3").program().orElseThrow();
        Program after = read("r = 3/7", "b: x² + y² + z² ≤ r² ∩ z ≤ 1/2").program().orElseThrow();
        assertEquals(before.shape(), after.shape());
        assertNotEquals(before.values(), after.values());
    }

    @Test
    void aNumberIsTurnedWhereItStands() {
        String line = "b = move(a, 1/2, 0, 0)";
        List<Turnable> n = Turnable.in(line);
        assertEquals(3, n.size());
        assertEquals("b = move(a, -1/2, 0, 0)", n.get(0).turned(line, 1, .25));
        assertEquals("r = 3/5", Turnable.in("r = 2/5").get(0).turned("r = 2/5", 1, .6));
        assertEquals(1, Turnable.in("x^2 ≤ 3").size(), "an exponent stays");
    }

    @Test
    void codesBecomeSigns() {
        assertEquals(new Signs.Typed("x² ≤ 1", 4), Signs.typed("x² <= 1", 5));
        assertEquals(new Signs.Typed("a ∩ b", 3), Signs.typed("a \\cap b", 6));
        assertEquals(new Signs.Typed("a < b", 3), Signs.typed("a < b", 3));
        assertEquals(new Signs.Typed("a ∪ q", 5), Signs.typed("a \\cup q", 8), "typed too fast to be heard letter by letter");
    }
}
