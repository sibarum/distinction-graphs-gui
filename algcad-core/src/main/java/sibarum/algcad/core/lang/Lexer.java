package sibarum.algcad.core.lang;

import java.util.ArrayList;
import java.util.List;

/** Takes a line apart. */
final class Lexer {

    enum Kind { NUMBER, NAME, SIGN, END }

    /**
     * @param text   as {@link Parser} reads it: {@code <=} for {@code ≤}, and one sign for each other way to write one
     * @param tight  whether nothing stands between it and the one before
     */
    record Token(Kind kind, String text, int start, int end, double value, boolean tight) {
        boolean is(String sign) {
            return kind == Kind.SIGN && text.equals(sign);
        }
    }

    private static final String RAISED = "⁰¹²³⁴⁵⁶⁷⁸⁹";

    static List<Token> read(String line) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int last = 0;
        while (i < line.length()) {
            char c = line.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            boolean tight = i == last && i > 0;
            int start = i;
            Token before = out.isEmpty() ? null : out.getLast();
            if (Character.isDigit(c) || c == '-' && i + 1 < line.length() && Character.isDigit(line.charAt(i + 1))
                    && before != null && before.is(",")) {
                i = digits(line, i + 1);
                double value = Double.parseDouble(line.substring(start, i));
                // 2/5 is one number, but x^2/5 and a/2/5 are not made of one.
                boolean alone = before == null || !before.is("^") && !before.is("/");
                if (alone && i + 1 < line.length() && line.charAt(i) == '/' && Character.isDigit(line.charAt(i + 1))) {
                    int end = digits(line, i + 1);
                    double under = Double.parseDouble(line.substring(i + 1, end));
                    if (under != 0 && (end == line.length() || line.charAt(end) != '^' && RAISED.indexOf(line.charAt(end)) < 0)) {
                        value /= under;
                        i = end;
                    }
                }
                out.add(new Token(Kind.NUMBER, line.substring(start, i), start, i, value, tight));
            } else if (RAISED.indexOf(c) >= 0) {
                int power = 0;
                while (i < line.length() && RAISED.indexOf(line.charAt(i)) >= 0) {
                    power = power * 10 + RAISED.indexOf(line.charAt(i++));
                }
                out.add(new Token(Kind.SIGN, "^", start, start, 0, true));
                out.add(new Token(Kind.NUMBER, "" + power, start, i, power, true));
            } else if (Character.isLetter(c)) {
                while (i < line.length() && (Character.isLetterOrDigit(line.charAt(i)) || line.charAt(i) == '_')
                        && RAISED.indexOf(line.charAt(i)) < 0) {
                    i++;
                }
                // What a particle has is one name: q.x, and its rates q.x' and q.x''.
                String rates = "";
                int whole = i;
                if (i + 1 < line.length() && line.charAt(i) == '.' && Character.isLetter(line.charAt(i + 1))) {
                    i++;
                    while (i < line.length() && Character.isLetterOrDigit(line.charAt(i)) && RAISED.indexOf(line.charAt(i)) < 0) {
                        i++;
                    }
                    whole = i;
                    while (i < line.length() && "'′″".indexOf(line.charAt(i)) >= 0) {
                        rates += line.charAt(i++) == '″' ? "''" : "'";
                    }
                }
                out.add(new Token(Kind.NAME, line.substring(start, whole) + rates, start, i, 0, tight));
            } else {
                String two = i + 1 < line.length() ? line.substring(i, i + 2) : "";
                String sign = switch (two) {
                    case "<=", ">=" -> two;
                    default -> switch (c) {
                        case '≤' -> "<=";
                        case '≥' -> ">=";
                        case '·', '×' -> "*";
                        case '−' -> "-";
                        case '\\' -> "∖";
                        default -> "" + c;
                    };
                };
                i += two.equals(sign) ? 2 : 1;
                if ("<= >= < > + - * / ^ ( ) , : = ∪ ∩ ∖ √ … ∇ ∈".indexOf(sign) < 0) {
                    throw new Unreadable("“" + sign + "” means nothing here");
                }
                out.add(new Token(Kind.SIGN, sign, start, i, 0, tight));
            }
            last = i;
        }
        out.add(new Token(Kind.END, "the end", line.length(), line.length(), 0, false));
        return out;
    }

    private static int digits(String line, int i) {
        while (i < line.length() && (Character.isDigit(line.charAt(i))
                || line.charAt(i) == '.' && i + 1 < line.length() && Character.isDigit(line.charAt(i + 1)))) {
            i++;
        }
        return i;
    }

    private Lexer() {
    }
}
