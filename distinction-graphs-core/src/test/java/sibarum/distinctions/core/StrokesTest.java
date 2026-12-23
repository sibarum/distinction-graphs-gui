package sibarum.distinctions.core;

import org.junit.jupiter.api.Test;
import sibarum.distinctions.core.graph.Value;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrokesTest {

    /** Whatever a value is written as can be drawn. */
    @Test
    void everyValueHasStrokes() {
        for (String s : List.of("0", "-1234567890", "22/7", "√5", "-√2/3", "i", "-i")) {
            Value v = Value.parse(s).orElseThrow(() -> new AssertionError(s));
            assertTrue(Strokes.of(v.toString()).isPresent(), v.toString());
        }
        assertTrue(Strokes.of("(1 + √5)/2").isPresent());
        assertTrue(Strokes.of("(3 - 2i√7)/2").isPresent());
        assertTrue(Strokes.of("x").isEmpty());
    }

    /** The line over a root covers the number under it and stops there. */
    @Test
    void aRootCoversItsNumberAndNoMore() {
        Strokes s = Strokes.of("√15/2").orElseThrow();
        float[] root = s.lines().get(0);
        float end = root[root.length - 2];
        float five = right(s, 3);
        assertTrue(end >= five, "over the 5");
        assertTrue(end < right(s, 4), "not over the 2");
        assertEquals(root[root.length - 1], root[root.length - 3], "level");
    }

    /** No stroke leaves the width it says, and the length is what is drawn. */
    @Test
    void itSaysHowWideAndHowLong() {
        Strokes one = Strokes.of("7").orElseThrow();
        assertEquals(8 / 12f, one.width(), 1e-6);
        assertEquals((8 + Math.hypot(5, 12)) / 12, one.length(), 1e-5);
        Strokes s = Strokes.of("(1 + √5)/2").orElseThrow();
        for (float[] line : s.lines()) {
            for (int i = 0; i < line.length; i += 2) {
                assertTrue(line[i] >= 0 && line[i] <= s.width() + 1e-5);
            }
        }
    }

    private static float right(Strokes s, int line) {
        float most = 0;
        float[] at = s.lines().get(line);
        for (int i = 0; i < at.length; i += 2) {
            most = Math.max(most, at[i]);
        }
        return most;
    }
}
