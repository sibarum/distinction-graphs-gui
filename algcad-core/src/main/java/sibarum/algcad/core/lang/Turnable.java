package sibarum.algcad.core.lang;

import sibarum.algcad.core.lang.Lexer.Kind;
import sibarum.algcad.core.lang.Lexer.Token;

import java.util.ArrayList;
import java.util.List;

/**
 * A number in a line that can be turned.
 *
 * @param text  as typed
 * @param below whether it may go below zero, as how far something is moved may
 */
public record Turnable(int start, int end, String text, double value, boolean below) {

    public static List<Turnable> in(String line) {
        List<Turnable> out = new ArrayList<>();
        try {
            List<Token> tokens = Lexer.read(line);
            for (int i = 0; i < tokens.size(); i++) {
                Token t = tokens.get(i);
                // The 0 of "at t = 0" is not one: a start is at the start.
                boolean when = i > 2 && tokens.get(i - 1).is("=") && tokens.get(i - 3).text().equals("at");
                if (t.kind() == Kind.NUMBER && !when && (i == 0 || !tokens.get(i - 1).is("^"))) {
                    boolean place = tokens.getFirst().text().contains(".") && i > 0
                            && (tokens.get(i - 1).is("(") || tokens.get(i - 1).is(","));
                    out.add(new Turnable(t.start(), t.end(), t.text(), t.value(),
                            place || i > 0 && tokens.get(i - 1).is(",") && line.contains("move(")));
                }
            }
        } catch (Unreadable e) {
            return List.of();   // the line says so itself
        }
        return out;
    }

    /** The most it can be turned to: as far again as it is, and a whole number. */
    public int most() {
        return Math.max(1, (int) Math.ceil(Math.abs(value) * 2));
    }

    /** The line with this turned {@code part} of the way from the least to {@code most}, as a fraction. */
    public String turned(String line, int most, double part) {
        int under = most <= 2 ? 50 : most <= 20 ? 10 : 1;
        long over = Math.round((below ? 2 * part - 1 : part) * most * under);
        long g = Math.max(1, gcd(Math.abs(over), under));
        String now = under / g == 1 ? "" + over / g : over / g + "/" + under / g;
        return line.substring(0, start) + now + line.substring(end);
    }

    /** How far it is turned now. */
    public double part(int most) {
        return Math.clamp(below ? (value / most + 1) / 2 : value / most, 0, 1);
    }

    private static long gcd(long a, long b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
