package sibarum.algcad.core.lang;

import sibarum.cott.ledger.Calculator;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The lines that are about numbers: {@code cott-ledger} hears them all, and says what follows. */
final class Numbers {

    private static final Pattern DECIMAL = Pattern.compile("~\\s+(-?\\d+(?:\\.\\d+)?)");
    private static final Pattern FRACTION = Pattern.compile("(-?\\d+)(?:/(\\d+))?");
    private static final String REJECTED = "Rejected! Reason: ";

    private final Calculator ledger = new Calculator();
    private final Map<String, String> asked = new HashMap<>();

    /** Say {@code line}; what is wrong with it, if anything. */
    Optional<String> say(String line) {
        asked.clear();
        String answer = ledger.enter(plain(line)).strip();
        return answer.startsWith(REJECTED) ? Optional.of(answer.substring(REJECTED.length()))
                : answer.isEmpty() ? Optional.empty() : Optional.of(answer);
    }

    String ask(String what) {
        return asked.computeIfAbsent(what, w -> ledger.enter(plain(w)).strip());
    }

    /** What {@code name} comes to, if that is settled. */
    Optional<Double> value(String name) {
        String answer = ask(name);
        Matcher decimal = DECIMAL.matcher(answer);
        if (decimal.find()) {
            return Optional.of(Double.parseDouble(decimal.group(1)));
        }
        Matcher fraction = FRACTION.matcher(answer);
        return fraction.matches() ? Optional.of(Double.parseDouble(fraction.group(1))
                / (fraction.group(2) == null ? 1 : Double.parseDouble(fraction.group(2)))) : Optional.empty();
    }

    /** As the ledger's own signs. */
    private static String plain(String line) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            int raised = "⁰¹²³⁴⁵⁶⁷⁸⁹".indexOf(c);
            if (raised >= 0) {
                boolean on = i > 0 && "⁰¹²³⁴⁵⁶⁷⁸⁹".indexOf(line.charAt(i - 1)) >= 0;
                out.append(on ? "" : "^").append(raised);
            } else {
                out.append(switch (c) {
                    case '≤' -> "<=";
                    case '≥' -> ">=";
                    case '·', '×' -> "*";
                    case '−' -> "-";
                    default -> "" + c;
                });
            }
        }
        return out.toString();
    }
}
