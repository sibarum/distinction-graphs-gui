package sibarum.algcad.core.lang;

import sibarum.algcad.core.lang.Lexer.Kind;
import sibarum.algcad.core.lang.Lexer.Token;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Reads the tokens of one line as a value or as a shape. */
final class Parser {

    /** A value. */
    sealed interface Value {
        /** A number as typed; {@code key} is where, so that it can be turned. */
        record Num(double value, String key) implements Value {}
        record Name(String name) implements Value {}
        record Two(char sign, Value a, Value b) implements Value {}
        record Minus(Value a) implements Value {}
        record Power(Value a, int n) implements Value {}
        record Call(String name, List<Value> args) implements Value {}
        /** Three numbers: a place, or how fast something goes. */
        record Triple(Value x, Value y, Value z) implements Value {}
        /** {@code ∇f(at)}: how fast a field changes there. */
        record Slope(String field, Value at) implements Value {}
        /** {@code …}: what the lines before this one come to ({@link Open}). */
        record Rest() implements Value {}
    }

    /** A shape: the places where something is so. */
    sealed interface Solid {
        /** Where {@code low} is no more than {@code high}. */
        record Within(Value low, Value high) implements Solid {}
        record Named(String name) implements Solid {}
        /** {@code ∪}, {@code ∩} or {@code ∖}. */
        record Of(char sign, Solid a, Solid b) implements Solid {}
        record Blend(Solid a, Solid b, Value over) implements Solid {}
        record Move(Solid a, Value x, Value y, Value z) implements Solid {}
        record Turn(Solid a, char axis, Value turns) implements Solid {}
        record Scale(Solid a, Value by) implements Solid {}
    }

    static final Set<String> FUNCTIONS = Set.of("sin", "cos", "exp", "abs", "sqrt");
    static final Set<String> SHAPERS = Set.of("move", "turn", "scale", "blend");

    private final List<Token> tokens;
    private final String line;
    private final Set<String> shapes;
    private int at;

    /** @param shapes what every shape is called, so that a name is known to be one */
    Parser(List<Token> tokens, int from, String line, Set<String> shapes) {
        this.tokens = tokens;
        this.line = line;
        this.shapes = shapes;
        this.at = from;
    }

    private Token now() {
        return tokens.get(at);
    }

    boolean take(String sign) {
        if (now().is(sign)) {
            at++;
            return true;
        }
        return false;
    }

    /** The next thing, taken when it is a name. */
    String name() {
        if (now().kind() != Kind.NAME) {
            throw new Unreadable(now().kind() == Kind.END ? "something is still missing at the end" : "“" + now().text() + "” does not fit there");
        }
        return tokens.get(at++).text();
    }

    void need(String sign) {
        if (!take(sign)) {
            throw new Unreadable(now().kind() == Kind.END ? "“" + sign + "” is still missing"
                    : "“" + sign + "” is missing before “" + now().text() + "”");
        }
    }

    void end() {
        if (now().kind() != Kind.END) {
            throw new Unreadable("“" + now().text() + "” does not fit there");
        }
    }

    Value wholeValue() {
        Value v = value();
        end();
        return v;
    }

    Solid wholeSolid() {
        Solid s = solid();
        end();
        return s;
    }

    // ------------------------------------------------------------------ shapes: ∩ goes before ∪ and ∖

    private Solid solid() {
        Solid s = overlap();
        while (now().is("∪") || now().is("∖")) {
            char sign = tokens.get(at++).text().charAt(0);
            s = new Solid.Of(sign, s, overlap());
        }
        return s;
    }

    private Solid overlap() {
        Solid s = one();
        while (take("∩")) {
            s = new Solid.Of('∩', s, one());
        }
        return s;
    }

    private Solid one() {
        Token t = now();
        boolean call = t.kind() == Kind.NAME && tokens.get(at + 1).is("(");
        if (call && SHAPERS.contains(t.text())) {
            return shaper();
        }
        if (t.kind() == Kind.NAME && shapes.contains(t.text())) {
            at++;
            return new Solid.Named(t.text());
        }
        if (!t.is("(")) {
            return within();
        }
        // A bracket opens a shape, or the first part of a comparison. Whichever got further says what is wrong.
        int start = at;
        try {
            return within();
        } catch (Unreadable value) {
            int reached = at;
            at = start + 1;
            try {
                Solid s = solid();
                need(")");
                return s;
            } catch (Unreadable solid) {
                throw at > reached ? solid : value;
            }
        }
    }

    private Solid within() {
        Value a = value();
        Solid all = null;
        while (now().is("<=") || now().is("<") || now().is(">=") || now().is(">")) {
            boolean up = tokens.get(at++).text().charAt(0) == '<';
            Value b = value();
            Solid w = up ? new Solid.Within(a, b) : new Solid.Within(b, a);
            all = all == null ? w : new Solid.Of('∩', all, w);
            a = b;
        }
        if (all == null) {
            throw new Unreadable(a instanceof Value.Name n ? "no shape is called " + n.name()
                    : "a shape needs ≤ or ≥, to say where its wall is");
        }
        return all;
    }

    private Solid shaper() {
        String name = tokens.get(at).text();
        at += 2;
        Solid a = solid();
        need(",");
        Solid out = switch (name) {
            case "move" -> {
                Value x = value();
                need(",");
                Value y = value();
                need(",");
                yield new Solid.Move(a, x, y, value());
            }
            case "turn" -> {
                Token axis = tokens.get(at++);
                if (!Set.of("x", "y", "z").contains(axis.text())) {
                    throw new Unreadable("turn needs x, y or z to turn about, as in turn(a, z, 1/8)");
                }
                need(",");
                yield new Solid.Turn(a, axis.text().charAt(0), value());
            }
            case "scale" -> new Solid.Scale(a, value());
            default -> {
                Solid b = solid();
                need(",");
                yield new Solid.Blend(a, b, value());
            }
        };
        need(")");
        return out;
    }

    // ------------------------------------------------------------------ values, as cott-ledger reads them

    Value value() {
        Value v = product();
        while (now().is("+") || now().is("-")) {
            char sign = tokens.get(at++).text().charAt(0);
            v = new Value.Two(sign, v, product());
        }
        return v;
    }

    private Value product() {
        Value v = signed();
        while (true) {
            if (now().is("*") || now().is("/")) {
                char sign = tokens.get(at++).text().charAt(0);
                v = new Value.Two(sign, v, signed());
            } else if (now().kind() == Kind.NUMBER || now().kind() == Kind.NAME && !shapes.contains(now().text())
                    || now().is("(") || now().is("√") || now().is("∇")) {
                v = new Value.Two('*', v, power());
            } else {
                return v;
            }
        }
    }

    private Value signed() {
        return take("-") ? new Value.Minus(signed()) : power();
    }

    private Value power() {
        Value v = atom();
        while (take("^")) {
            Token n = tokens.get(at++);
            if (n.kind() != Kind.NUMBER || n.value() != Math.rint(n.value()) || n.value() < 0 || n.value() > 12) {
                throw new Unreadable("an exponent in a shape is a whole number, up to 12");
            }
            v = new Value.Power(v, (int) n.value());
        }
        return v;
    }

    private Value atom() {
        Token t = tokens.get(at);
        if (t.kind() == Kind.END) {
            throw new Unreadable("something is still missing at the end");
        }
        at++;
        if (t.kind() == Kind.NUMBER) {
            return new Value.Num(t.value(), line + ":" + t.start());
        }
        if (t.is("√")) {
            return new Value.Call("sqrt", List.of(atom()));
        }
        if (t.is("…")) {
            return new Value.Rest();
        }
        if (t.is("∇")) {
            String field = name();
            need("(");
            Value of = value();
            need(")");
            return new Value.Slope(field, of);
        }
        if (t.is("(")) {
            Value v = value();
            if (take(",")) {
                Value y = value();
                need(",");
                v = new Value.Triple(v, y, value());
            }
            need(")");
            return v;
        }
        if (t.kind() != Kind.NAME) {
            at--;
            throw new Unreadable("“" + t.text() + "” does not fit there");
        }
        // As in the ledger: with the bracket right after it a name is called, and otherwise multiplied.
        if (now().is("(") && now().tight()) {
            at++;
            List<Value> args = new ArrayList<>(List.of(value()));
            while (take(",")) {
                args.add(value());
            }
            need(")");
            return new Value.Call(t.text(), args);
        }
        return FUNCTIONS.contains(t.text()) ? new Value.Call(t.text(), List.of(power())) : new Value.Name(t.text());
    }
}
