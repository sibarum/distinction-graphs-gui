package sibarum.distinctions.core.graph;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Exact values: what they are written as, and that nothing about them is rounded. */
class ValueTest {

    private static Value v(String text) {
        return Value.parse(text).orElseThrow(() -> new AssertionError("not read: " + text));
    }

    @Test
    void readsWhatAPersonTypes() {
        assertEquals("3", v("3").toString());
        assertEquals("-2/3", v(" -4 / 6 ").toString());
        assertEquals("1/2", v("0.50").toString());
        assertEquals("i", v("i").toString());
        assertEquals("-2i", v("−2i").toString());
        assertEquals("2√2", v("√8").toString());
        assertEquals("3√5/2", v("3sqrt(5)/2").toString());
        assertEquals("3", v("√9").toString());
        for (String no : new String[] {"", "-", "x", "1/0", "2 3 x", "1e9", "√", "/2"}) {
            assertEquals(Optional.empty(), Value.parse(no), no);
        }
    }

    @Test
    void arithmeticIsExact() {
        Value golden = v("√5").plus(Value.ONE).orElseThrow().over(Value.of(2)).orElseThrow();
        assertEquals("(1 + √5)/2", golden.toString());
        assertEquals(golden.plus(Value.ONE), golden.times(golden));
        assertEquals("1.61803", golden.approximate());
        assertEquals("-1", v("i").times(v("i")).orElseThrow().toString());
        assertEquals("-i", Value.ONE.over(v("i")).orElseThrow().toString());
        assertEquals("i√3", Value.of(-3).root().orElseThrow().toString());
        assertEquals("√6/3", Value.of(2, 3).root().orElseThrow().toString());
    }

    @Test
    void twoRootsAtOnceAreBeyondItAndSaySo() {
        assertEquals(Optional.empty(), v("√2").plus(v("√3")));
        assertEquals(Optional.empty(), v("√2").times(v("√3")));
        assertEquals(Optional.empty(), v("√2").root());
    }
}
