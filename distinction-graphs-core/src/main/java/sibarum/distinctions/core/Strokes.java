package sibarum.distinctions.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A value as a beam would write it: straight strokes in the order they are drawn, as on a vector display or a plotter.
 * It has the characters a {@link sibarum.distinctions.core.graph.Value} is written with, and no others.
 *
 * @param lines each stroke's points, x and y in turn, a digit being 1 high from 0 at its top; what is over a root is above that
 * @param width  how far the last goes right
 * @param length how far the beam travels while it is on
 */
public record Strokes(List<float[]> lines, float width, float length) {

    /** How high a digit is, in the units below. */
    private static final float TALL = 12;
    private static final float GAP = 4;
    private static final float SPACE = 5;
    /** Where the line over what is under a root is. */
    private static final float OVER = -2.5f;

    /** A character: how wide, and its strokes, each point two hexadecimal digits: x, then y down from the top. */
    private record Glyph(int wide, String strokes) {
    }

    private static final Map<Character, Glyph> GLYPHS = new HashMap<>();

    static {
        glyph('0', 8, "20 60 82 8a 6c 2c 0a 02 20");
        glyph('1', 6, "03 30 3c;0c 6c");
        glyph('2', 8, "02 20 60 82 84 0c 8c");
        glyph('3', 8, "02 20 60 82 84 66 36;66 88 8a 6c 2c 0a");
        glyph('4', 8, "6c 60 08 88");
        glyph('5', 8, "80 10 05 65 87 8a 6c 2c 0a");
        glyph('6', 8, "82 60 20 02 0a 2c 6c 8a 87 65 25 07");
        glyph('7', 8, "00 80 3c");
        glyph('8', 8, "26 04 02 20 60 82 84 66 26 08 0a 2c 6c 8a 88 66");
        glyph('9', 8, "0a 2c 6c 8a 82 60 20 02 05 27 67 85");
        glyph('+', 8, "43 4b;07 87");
        glyph('-', 8, "07 87");
        glyph('/', 6, "0d 60");
        glyph('(', 3, "30 03 09 3c");
        glyph(')', 3, "00 33 39 0c");
        glyph('i', 6, "05 35 3c;0c 6c;30 32");
        glyph('√', 7, "07 26 4c");
    }

    private static void glyph(char c, int wide, String strokes) {
        GLYPHS.put(c, new Glyph(wide, strokes));
    }

    public Strokes {
        lines = List.copyOf(lines);
    }

    /** {@code text} in strokes, or empty when it has a character there are none for. */
    public static Optional<Strokes> of(String text) {
        List<float[]> out = new ArrayList<>();
        float x = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                x += SPACE;
                continue;
            }
            Glyph g = GLYPHS.get(c);
            if (g == null) {
                return Optional.empty();
            }
            for (String stroke : g.strokes.split(";")) {
                String[] points = stroke.split(" ");
                boolean root = c == '√';
                float[] line = new float[points.length * 2 + (root ? 4 : 0)];
                for (int p = 0; p < points.length; p++) {
                    line[2 * p] = (x + Character.digit(points[p].charAt(0), 16)) / TALL;
                    line[2 * p + 1] = Character.digit(points[p].charAt(1), 16) / TALL;
                }
                if (root) {
                    // Up, and along over the whole of the number under it.
                    line[line.length - 4] = (x + g.wide) / TALL;
                    line[line.length - 1] = line[line.length - 3] = OVER / TALL;
                    line[line.length - 2] = (x + g.wide + under(text, i + 1)) / TALL;
                }
                out.add(line);
            }
            x += g.wide + (c == '√' ? GAP / 2 : GAP);
        }
        float length = 0;
        for (float[] line : out) {
            for (int i = 2; i < line.length; i += 2) {
                length += (float) Math.hypot(line[i] - line[i - 2], line[i + 1] - line[i - 1]);
            }
        }
        return Optional.of(new Strokes(out, Math.max(0, x - GAP) / TALL, length));
    }

    /** How far the digits from {@code from} on go, and a little over. */
    private static float under(String text, int from) {
        float wide = GAP / 2;
        for (int i = from; i < text.length() && Character.isDigit(text.charAt(i)); i++) {
            wide += GLYPHS.get(text.charAt(i)).wide + (i == from ? 0 : GAP);
        }
        return wide;
    }
}
