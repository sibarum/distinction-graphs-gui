package sibarum.algcad.core.lang;

import sibarum.algcad.core.lang.Lexer.Kind;
import sibarum.algcad.core.lang.Lexer.Token;
import sibarum.algcad.core.lang.Parser.Solid;
import sibarum.algcad.core.lang.Parser.Value;
import sibarum.algcad.core.lang.Program.Op;
import sibarum.algcad.core.lang.Reading.Note;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Reads lines. Each is about a shape ({@code a: x² + y² ≤ r²}, {@code c = a ∖ b}), a function
 * ({@code g(x, y): sin x cos y}) or numbers ({@code r + d = 1}), or asks something ({@code volume(c)}, {@code r^2}). A line
 * that cannot be read says why, and the others are read without it. Where a line stands does not matter.
 */
public final class Reader {

    private static final Set<String> POINT = Set.of("x", "y", "z");
    private static final int DEEP = 60;

    private record Function(int line, List<String> params, Value body) {
    }

    private record Shape(int line, Solid solid) {
    }

    private final Map<Integer, Note> notes = new HashMap<>();
    private final Map<Integer, Reading.Kind> kinds = new HashMap<>();
    private final Map<String, Function> functions = new HashMap<>();
    /** By name, and by {@code #id} for one that has none. */
    private final Map<String, Shape> shapes = new LinkedHashMap<>();
    private final Numbers numbers = new Numbers();
    private Nodes nodes = new Nodes();
    /** What the roots in the inequality being read are of, where that may be below zero; null outside of one. */
    private Set<Integer> roots;

    public static Reading read(List<Line> lines) {
        return new Reader().all(lines);
    }

    private Reading all(List<Line> lines) {
        Map<Integer, List<Token>> tokens = new LinkedHashMap<>();
        Map<Integer, String> texts = new HashMap<>();
        for (Line l : lines) {
            if (l.text().isBlank() || l.text().strip().startsWith("#")) {
                kinds.put(l.id(), Reading.Kind.REMARK);
                continue;
            }
            texts.put(l.id(), l.text());
            attempt(l.id(), () -> tokens.put(l.id(), Lexer.read(l.text())));
        }
        // What is called what comes first, so that a line can use one below it.
        Set<String> names = new HashSet<>();
        tokens.forEach((id, t) -> kinds.put(id, kind(t)));
        boolean more = true;
        while (more) {
            more = false;
            for (var e : tokens.entrySet()) {
                List<Token> t = e.getValue();
                if (kinds.get(e.getKey()) != Reading.Kind.FUNCTION && defines(t) && !names.contains(t.get(0).text())
                        && (kinds.get(e.getKey()) == Reading.Kind.SHAPE || t.size() == 4 && names.contains(t.get(2).text()))) {
                    kinds.put(e.getKey(), Reading.Kind.SHAPE);
                    more |= names.add(t.get(0).text());
                }
            }
        }
        tokens.forEach((id, t) -> attempt(id, () -> take(id, t, texts.get(id), names)));
        settled(tokens, texts, names);

        Map<String, Integer> made = new LinkedHashMap<>();
        shapes.forEach((name, s) -> attempt(s.line(), () -> made.put(name, whole(name))));
        Set<String> used = new HashSet<>();
        // One that cannot be read still uses what it names, or half a line would bring its parts out to be looked at.
        tokens.forEach((id, t) -> {
            if (kinds.get(id) == Reading.Kind.SHAPE) {
                t.stream().skip(defines(t) ? 2 : 0).map(Token::text).filter(names::contains).forEach(used::add);
            }
        });
        List<String> drawn = made.keySet().stream().filter(name -> !used.contains(name)).toList();
        List<Integer> roots = drawn.stream().map(made::get).toList();
        Optional<Program> program = roots.stream().reduce(nodes::min).map(this::program);
        Map<Integer, Program> volumes = new HashMap<>();
        tokens.forEach((id, t) -> {
            if (kinds.get(id) == Reading.Kind.QUESTION && t.get(0).text().equals("volume")) {
                attempt(id, () -> {
                    if (t.size() != 5 || !t.get(1).is("(") || !t.get(3).is(")")) {
                        throw new Unreadable("it is asked as volume(a)");
                    }
                    String of = t.get(2).text();
                    if (!shapes.containsKey(of)) {
                        throw new Unreadable(names.contains(of) ? of + " cannot be read yet" : "no shape is called " + of);
                    }
                    if (drawn.equals(List.of(of))) {
                        volumes.put(id, program.orElseThrow());   // the same one, which need not be measured twice
                        return;
                    }
                    nodes = new Nodes();
                    volumes.put(id, program(whole(of)));
                });
            }
        });
        return new Reading(notes, kinds, drawn, program, volumes);
    }

    /** The nodes are in order as they were made, so the root can be made of any before it. */
    private Program program(int root) {
        return nodes.program(root);
    }

    private void attempt(int line, Runnable what) {
        try {
            what.run();
        } catch (Unreadable e) {
            notes.putIfAbsent(line, new Note(e.getMessage(), true));
        }
    }

    // ------------------------------------------------------------------ what a line is about

    private static boolean defines(List<Token> t) {
        return t.get(0).kind() == Kind.NAME && !POINT.contains(t.get(0).text()) && (t.get(1).is(":") || t.get(1).is("="));
    }

    private static Reading.Kind kind(List<Token> t) {
        boolean compares = false;
        boolean joins = false;
        boolean equals = false;
        boolean point = false;
        boolean colon = false;
        for (Token k : t) {
            compares |= k.is("<=") || k.is("<") || k.is(">=") || k.is(">");
            joins |= k.is("∪") || k.is("∩") || k.is("∖") || k.kind() == Kind.NAME && Parser.SHAPERS.contains(k.text());
            equals |= k.is("=");
            point |= k.kind() == Kind.NAME && POINT.contains(k.text());
            colon |= k.is(":");
        }
        if (t.get(0).kind() == Kind.NAME && t.get(1).is("(") && colon) {
            return Reading.Kind.FUNCTION;
        }
        if (joins || compares && point || defines(t) && t.get(1).is(":")) {
            return Reading.Kind.SHAPE;
        }
        return equals || compares ? Reading.Kind.NUMBER : Reading.Kind.QUESTION;
    }

    private void take(int id, List<Token> t, String text, Set<String> names) {
        switch (kinds.get(id)) {
            case SHAPE -> {
                boolean named = defines(t);
                String name = named ? t.get(0).text() : "#" + id;
                if (shapes.containsKey(name)) {
                    throw new Unreadable(name + " is another shape already");
                }
                shapes.put(name, new Shape(id, new Parser(t, named ? 2 : 0, "" + id, names).wholeSolid()));
            }
            case FUNCTION -> {
                List<String> params = new ArrayList<>();
                int i = 2;
                while (t.get(i).kind() == Kind.NAME) {
                    params.add(t.get(i++).text());
                    i += t.get(i).is(",") ? 1 : 0;
                }
                if (!t.get(i).is(")") || !t.get(i + 1).is(":")) {
                    throw new Unreadable("a function is written as g(x, y): x + y");
                }
                // In the body a parameter is itself, whatever a shape is called.
                Set<String> others = new HashSet<>(names);
                params.forEach(others::remove);
                functions.put(t.get(0).text(), new Function(id, params, new Parser(t, i + 2, "" + id, others).wholeValue()));
            }
            case NUMBER -> numbers.say(text).ifPresent(why -> {
                throw new Unreadable(why);
            });
            default -> {
            }
        }
    }

    /** What the lines about numbers come to: under each, what it settles that it does not say outright. */
    private void settled(Map<Integer, List<Token>> tokens, Map<Integer, String> texts, Set<String> shapeNames) {
        tokens.forEach((id, t) -> {
            if (notes.containsKey(id)) {
                return;
            }
            if (kinds.get(id) == Reading.Kind.QUESTION && !t.get(0).text().equals("volume")) {
                if (t.size() == 2 && shapeNames.contains(t.get(0).text())) {
                    notes.put(id, new Note("a shape", false));
                } else {
                    notes.put(id, new Note("= " + numbers.ask(texts.get(id)).replace("  ~  ", " ≈ "), false));
                }
            } else if (kinds.get(id) == Reading.Kind.NUMBER && !(defines(t) && t.size() == 4 && t.get(2).kind() == Kind.NUMBER)) {
                Set<String> said = new LinkedHashSet<>();
                for (Token k : t) {
                    if (k.kind() == Kind.NAME && numbers.value(k.text()).isPresent()) {
                        said.add(k.text() + " = " + numbers.ask(k.text()).replace("  ~  ", " ≈ "));
                    }
                }
                if (!said.isEmpty()) {
                    notes.put(id, new Note(String.join(",  ", said), false));
                }
            }
        });
    }

    // ------------------------------------------------------------------ to nodes

    /** The distance to the shape called {@code name}. */
    private int whole(String name) {
        return solid(new Solid.Named(name), nodes.x(), nodes.y(), nodes.z(), nodes.constant(1), 0);
    }

    /**
     * The distance to {@code s} from the point {@code x, y, z}, each a node.
     *
     * @param size how many times its own size it is drawn at, by which any length in it is multiplied
     */
    private int solid(Solid s, int x, int y, int z, int size, int depth) {
        if (depth > DEEP) {
            throw new Unreadable("it is made of itself");
        }
        int d = depth + 1;
        return switch (s) {
            case Solid.Within w -> {
                Map<String, Integer> here = Map.of("x", x, "y", y, "z", z);
                roots = new LinkedHashSet<>();
                int in = nodes.distance(nodes.sub(value(w.low(), here, d), value(w.high(), here, d)));
                // Where a root in it has no value, it is not so.
                for (int under : roots) {
                    in = nodes.max(in, nodes.distance(nodes.neg(under)));
                }
                roots = null;
                yield in;
            }
            case Solid.Named n -> {
                Shape of = shapes.get(n.name());
                if (of == null) {
                    throw new Unreadable(n.name() + " cannot be read yet");
                }
                yield solid(of.solid(), x, y, z, size, d);
            }
            case Solid.Of o -> {
                int a = solid(o.a(), x, y, z, size, d);
                int b = solid(o.b(), x, y, z, size, d);
                yield o.sign() == '∪' ? nodes.min(a, b) : nodes.max(a, o.sign() == '∩' ? b : nodes.neg(b));
            }
            case Solid.Blend b -> {
                int p = solid(b.a(), x, y, z, size, d);
                int q = solid(b.b(), x, y, z, size, d);
                int k = nodes.mul(nodes.max(plain(b.over(), d), nodes.constant(1e-3)), size);
                int h = nodes.div(nodes.max(nodes.sub(k, nodes.of(Op.ABS, nodes.sub(p, q))), nodes.constant(0)), k);
                yield nodes.sub(nodes.min(p, q), nodes.mul(nodes.mul(h, h), nodes.mul(k, nodes.constant(.25))));
            }
            case Solid.Move m -> solid(m.a(), nodes.sub(x, plain(m.x(), d)), nodes.sub(y, plain(m.y(), d)),
                    nodes.sub(z, plain(m.z(), d)), size, d);
            case Solid.Scale c -> {
                int by = plain(c.by(), d);
                yield solid(c.a(), nodes.div(x, by), nodes.div(y, by), nodes.div(z, by), nodes.mul(size, nodes.abs(by)), d);
            }
            case Solid.Turn t -> {
                int angle = nodes.mul(plain(t.turns(), d), nodes.constant(2 * Math.PI));
                int cos = nodes.of(Op.COS, angle);
                int sin = nodes.of(Op.SIN, angle);
                yield switch (t.axis()) {
                    case 'x' -> solid(t.a(), x, back(y, z, cos, sin), forth(y, z, cos, sin), size, d);
                    case 'y' -> solid(t.a(), forth(z, x, cos, sin), y, back(z, x, cos, sin), size, d);
                    default -> solid(t.a(), back(x, y, cos, sin), forth(x, y, cos, sin), z, size, d);
                };
            }
        };
    }

    private int back(int a, int b, int cos, int sin) {
        return nodes.add(nodes.mul(a, cos), nodes.mul(b, sin));
    }

    private int forth(int a, int b, int cos, int sin) {
        return nodes.sub(nodes.mul(b, cos), nodes.mul(a, sin));
    }

    /** A value that is the same everywhere. */
    private int plain(Value v, int depth) {
        roots = null;   // left by an inequality that could not be read
        return value(v, Map.of(), depth);
    }

    private int value(Value v, Map<String, Integer> here, int depth) {
        if (depth > DEEP) {
            throw new Unreadable("it is made of itself");
        }
        int d = depth + 1;
        return switch (v) {
            case Value.Num n -> nodes.number(n.key(), n.value());
            case Value.Minus m -> nodes.neg(value(m.a(), here, d));
            case Value.Power p -> nodes.power(value(p.a(), here, d), p.n());
            case Value.Name n -> {
                Integer known = here.get(n.name());
                if (known != null) {
                    yield known;
                }
                if (POINT.contains(n.name())) {
                    throw new Unreadable(n.name() + " cannot be used there: it is not one number");
                }
                Optional<Double> is = numbers.value(n.name());
                if (is.isEmpty()) {
                    throw new Unreadable("nothing says yet what " + n.name() + " is");
                }
                yield nodes.number(n.name(), is.get());
            }
            case Value.Two t -> {
                int a = value(t.a(), here, d);
                int b = value(t.b(), here, d);
                yield switch (t.sign()) {
                    case '+' -> nodes.add(a, b);
                    case '-' -> nodes.sub(a, b);
                    case '*' -> nodes.mul(a, b);
                    default -> nodes.div(a, b);
                };
            }
            case Value.Call c -> {
                List<Integer> args = c.args().stream().map(a -> value(a, here, d)).toList();
                Function f = functions.get(c.name());
                if (f != null) {
                    if (f.params().size() != args.size()) {
                        throw new Unreadable(c.name() + " takes " + f.params().size() + ", and has " + args.size());
                    }
                    Map<String, Integer> inside = new HashMap<>();
                    for (int i = 0; i < args.size(); i++) {
                        inside.put(f.params().get(i), args.get(i));
                    }
                    yield value(f.body(), inside, d);
                }
                if (!Parser.FUNCTIONS.contains(c.name())) {
                    throw new Unreadable("no function is called " + c.name());
                }
                if (c.name().equals("sqrt") && roots != null && !nodes.neverBelowZero(args.get(0))) {
                    roots.add(args.get(0));
                    yield nodes.of(Op.SQRT, nodes.max(args.get(0), nodes.constant(0)));
                }
                yield nodes.of(Op.valueOf(c.name().toUpperCase(java.util.Locale.ROOT)), args.get(0));
            }
        };
    }
}
