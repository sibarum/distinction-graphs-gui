package sibarum.algcad.core.lang;

import java.util.LinkedHashMap;
import java.util.Map;

/** What can be typed for a sign no keyboard has. */
public final class Signs {

    /** What is typed, and its sign. */
    public static final Map<String, String> CODES = new LinkedHashMap<>();

    static {
        CODES.put("<=", "≤");
        CODES.put(">=", "≥");
        CODES.put("^2", "²");
        CODES.put("^3", "³");
        CODES.put("\\cap", "∩");
        CODES.put("\\cup", "∪");
        CODES.put("\\cut", "∖");
        CODES.put("\\sqrt", "√");
        CODES.put("...", "…");
        CODES.put("\\grad", "∇");
        CODES.put("\\in", "∈");
        CODES.put("\\R", "ℝ");
    }

    /** A line, and where the caret is in it. */
    public record Typed(String text, int caret) {
    }

    /**
     * {@code text} with every code in it made its sign, and the caret where it was among the letters. All of it and not only
     * what is before the caret, since fast typing is heard several letters at a time.
     */
    public static Typed typed(String text, int caret) {
        String now = text;
        int at = caret;
        for (var code : CODES.entrySet()) {
            int from;
            while ((from = now.indexOf(code.getKey())) >= 0) {
                int end = from + code.getKey().length();
                now = now.substring(0, from) + code.getValue() + now.substring(end);
                at = at >= end ? at - code.getKey().length() + code.getValue().length() : Math.min(at, from + 1);
            }
        }
        return new Typed(now, at);
    }

    private Signs() {
    }
}
