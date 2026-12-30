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
 * ({@code g(x, y): sin x cos y}), a field ({@code f = x² + y²}, which is the same in a point), a particle
 * ({@code q.x'' = -∇f(q.x) + …}) or numbers ({@code r + d = 1}), or asks something ({@code volume(c)}, {@code r^2}). A line
 * that cannot be read says why, and the others are read without it. Where a line stands does not matter.
 */
public final class Reader {

    private static final Set<String> POINT = Set.of("x", "y", "z");
    private static final int DEEP = 60;

    private record Function(int line, List<String> params, Value body) {
    }

    private record Shape(int line, Solid solid) {
    }

    /** A line's part of a field or of a particle's rule. */
    private record Term(int line, Open open) {
    }

    /** What a particle starts with: {@code q.x} or {@code q.x'}. */
    private record Start(int line, Value value) {
    }

    private final Map<Integer, Note> notes = new HashMap<>();
    private final Map<Integer, Reading.Kind> kinds = new HashMap<>();
    private final Map<String, Function> functions = new HashMap<>();
    /** By name, and by {@code #id} for one that has none. */
    private final Map<String, Shape> shapes = new LinkedHashMap<>();
    /** What each line gives of a field, in the order of the lines, by the field's name; and its name when nothing could be read. */
    private final Map<String, List<Term>> fields = new LinkedHashMap<>();
    /** The particle's name, or null; what it starts with, and what each line gives of its rule. */
    private String particle;
    private final Map<String, Start> starts = new HashMap<>();
    private final List<Term> rules = new ArrayList<>();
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
                if (kinds.get(e.getKey()) != Reading.Kind.FUNCTION && kinds.get(e.getKey()) != Reading.Kind.PARTICLE && defines(t) && !names.contains(t.get(0).text())
                        && (kinds.get(e.getKey()) == Reading.Kind.SHAPE || t.size() == 4 && names.contains(t.get(2).text()))) {
                    kinds.put(e.getKey(), Reading.Kind.SHAPE);
                    more |= names.add(t.get(0).text());
                }
            }
        }
        fieldsAmong(tokens, names);
        tokens.forEach((id, t) -> attempt(id, () -> take(id, t, texts.get(id), names)));
        fields.forEach(this::field);
        // Each once by itself, so that one nothing uses still says what is wrong with it.
        fields.values().forEach(terms -> terms.forEach(t -> attempt(t.line(), () -> {
            roots = new LinkedHashSet<>();
            value(t.open().value(), Map.of("x", nodes.x(), "y", nodes.y(), "z", nodes.z()), 0);
        })));
        roots = null;
        // A point takes three of the numbers' places in the shader.
        boolean point = kinds.containsValue(Reading.Kind.PARTICLE);
        nodes = new Nodes(point ? Program.SLOTS - 3 : Program.SLOTS);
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
        Optional<Motion> motion = motion();
        // With no shape at all there is still the point to see.
        boolean alone = motion.isPresent() && !kinds.containsValue(Reading.Kind.SHAPE);
        return new Reading(notes, kinds, drawn, alone ? Optional.of(Program.NOTHING) : program, volumes, motion);
    }

    // ------------------------------------------------------------------ fields

    /** A line about numbers is about a field when it is of a point, or of a field, or adds to one; and a comparison with one is a shape. */
    private void fieldsAmong(Map<Integer, List<Token>> tokens, Set<String> names) {
        boolean more = true;
        while (more) {
            more = false;
            for (var e : tokens.entrySet()) {
                List<Token> t = e.getValue();
                if (kinds.get(e.getKey()) != Reading.Kind.NUMBER) {
                    continue;
                }
                boolean compares = t.stream().anyMatch(k -> k.is("<=") || k.is("<") || k.is(">=") || k.is(">"));
                boolean defines = defines(t) && t.get(1).is("=");
                boolean of = t.stream().skip(defines ? 2 : 0).anyMatch(k -> k.is("…")
                        || k.kind() == Kind.NAME && (POINT.contains(k.text()) || fields.containsKey(k.text())));
                if (defines && !compares && (of || fields.containsKey(t.get(0).text()))) {
                    kinds.put(e.getKey(), Reading.Kind.FIELD);
                    fields.putIfAbsent(t.get(0).text(), new ArrayList<>());
                    more = true;
                } else if (compares && of) {
                    kinds.put(e.getKey(), Reading.Kind.SHAPE);
                    if (defines) {
                        names.add(t.get(0).text());
                    }
                    more = true;
                }
            }
        }
    }

    /** What {@code name} is, from every line that gives some of it: a function of the point. */
    private void field(String name, List<Term> terms) {
        if (terms.isEmpty() || clash(name, terms)) {
            return;
        }
        List<String> point = List.of("x", "y", "z");
        functions.put(name, new Function(terms.getFirst().line(), point, sum(terms)));
    }

    /** Each line that gives all of {@code name} says so when another gives some of it too. */
    private boolean clash(String name, List<Term> terms) {
        List<Term> whole = terms.size() < 2 ? List.of() : terms.stream().filter(t -> !t.open().open()).toList();
        whole.forEach(t -> notes.putIfAbsent(t.line(),
                new Note("this gives all of " + name + ", and another line gives some: end each in + …", true)));
        return !whole.isEmpty();
    }

    private static Value sum(List<Term> terms) {
        return terms.stream().map(t -> t.open().value()).reduce((a, b) -> new Value.Two('+', a, b)).orElseThrow();
    }

    // ------------------------------------------------------------------ the particle

    private void particle(int id, List<Token> t, Set<String> names) {
        Parser p = new Parser(t, 0, "" + id, names);
        String what = p.name();
        if (!what.contains(".")) {
            throw new Unreadable("a line about a particle begins with what it is about, as in q.x");
        }
        if (p.take("∈")) {
            place(what, "q.x");
            if (t.size() != 6 || !t.get(2).text().equals("ℝ") || !t.get(3).is("^") || t.get(4).value() != 3) {
                throw new Unreadable("so far a particle has only a place, " + what + " ∈ ℝ³");
            }
            return;
        }
        if (t.stream().anyMatch(k -> k.text().equals("at") && k.kind() == Kind.NAME)) {
            Map<String, Start> said = new LinkedHashMap<>();
            while (!what.equals("at")) {
                place(what, "q.x or q.x'");
                p.need("=");
                if (what.endsWith("''") || starts.containsKey(what) || said.put(what, new Start(id, p.value())) != null) {
                    throw new Unreadable(what.endsWith("''") ? "only q.x and q.x' have a start: " + what + " is a rule" : what + " has a start already");
                }
                if (!p.take(",")) {
                    throw new Unreadable("a start ends in “, at t = 0”");
                }
                what = p.name();
            }
            boolean time = p.name().equals("t") && p.take("=");
            if (!time || !(p.value() instanceof Value.Num n) || n.value() != 0) {
                throw new Unreadable("a start ends in “, at t = 0”");
            }
            p.end();
            starts.putAll(said);
            return;
        }
        place(what, "q.x''");
        p.need("=");
        if (!what.endsWith("''")) {
            throw new Unreadable("so far only " + what.replace("'", "") + "'' has a rule. A start ends in “, at t = 0”");
        }
        rules.add(new Term(id, Open.of(p.wholeValue())));
    }

    /** Refuses what is not a place or its rates, and another particle than the first. */
    private void place(String what, String like) {
        String[] parts = what.split("\\.", 2);
        if (!parts[1].replace("'", "").equals("x") || parts[1].length() > 3) {
            throw new Unreadable("so far a particle has only a place and its rates, as in " + like);
        }
        if (particle != null && !particle.equals(parts[0])) {
            throw new Unreadable("one particle at a time so far, and " + particle + " is the first");
        }
        particle = parts[0];
    }

    /** The particle, when everything it needs is said. */
    private Optional<Motion> motion() {
        if (particle == null) {
            return Optional.empty();
        }
        Start at = starts.get(particle + ".x");
        Start rate = starts.get(particle + ".x'");
        int line = !rules.isEmpty() ? rules.getFirst().line() : rate != null ? rate.line() : -1;
        if (at == null || rate == null && !rules.isEmpty()) {
            if (line >= 0) {
                notes.putIfAbsent(line, new Note("nothing says where " + particle + " starts: " + particle + ".x = (1, 0, 0), "
                        + particle + ".x' = (0, 1, 0), at t = 0", true));
            }
            return Optional.empty();
        }
        if (clash(particle + ".x''", rules)) {
            return Optional.empty();
        }
        Optional<Motion.Place> from = start(at);
        Optional<Motion.Place> going = rate == null ? Optional.of(Motion.Place.ZERO) : start(rate);
        nodes = new Nodes();
        int[] rates = {nodes.number("x'", 0), nodes.number("y'", 0), nodes.number("z'", 0)};   // the first three, always
        int[] pull = {nodes.constant(0), nodes.constant(0), nodes.constant(0)};
        boolean[] good = {from.isPresent() && going.isPresent()};
        for (Term t : rules) {
            boolean[] read = {false};
            attempt(t.line(), () -> {
                int[] one = many(t.open().value(), rates, 0);
                if (one.length != 3) {
                    throw new Unreadable(particle + ".x'' has three parts, and this is one number");
                }
                for (int a = 0; a < 3; a++) {
                    pull[a] = nodes.add(pull[a], one[a]);
                }
                read[0] = true;
            });
            good[0] &= read[0];
        }
        return !good[0] ? Optional.empty() : Optional.of(new Motion(particle, from.get(), going.get(),
                List.of(nodes.program(pull[0]), nodes.program(pull[1]), nodes.program(pull[2]))));
    }

    private Optional<Motion.Place> start(Start s) {
        Motion.Place[] out = {null};
        attempt(s.line(), () -> {
            nodes = new Nodes();
            int[] n = many(s.value(), null, 0);
            if (n.length != 3) {
                throw new Unreadable("it has three parts, as in (1, 0, 0)");
            }
            double[] v = new double[3];
            for (int a = 0; a < 3; a++) {
                Program p = nodes.program(n[a]);
                v[a] = p.at(0, 0, 0, p.room());
                if (!Double.isFinite(v[a])) {
                    throw new Unreadable("it has no value");
                }
            }
            out[0] = new Motion.Place(v[0], v[1], v[2]);
        });
        return Optional.ofNullable(out[0]);
    }

    /**
     * A value of one part or of three.
     *
     * @param rates the particle's rate, or null in a start, where it is not anywhere yet
     */
    private int[] many(Value v, int[] rates, int depth) {
        if (depth > DEEP) {
            throw new Unreadable("it is made of itself");
        }
        int d = depth + 1;
        return switch (v) {
            case Value.Num n -> new int[] {plain(n, d)};
            case Value.Name n -> {
                if (!n.name().contains(".")) {
                    yield new int[] {plain(n, d)};
                }
                if (rates != null && n.name().equals(particle + ".x")) {
                    yield new int[] {nodes.x(), nodes.y(), nodes.z()};
                }
                if (rates != null && n.name().equals(particle + ".x'")) {
                    yield rates;
                }
                throw new Unreadable(n.name() + " cannot be used there");
            }
            case Value.Triple t -> new int[] {one(t.x(), rates, d), one(t.y(), rates, d), one(t.z(), rates, d)};
            case Value.Minus m -> each(many(m.a(), rates, d), nodes::neg);
            case Value.Power p -> new int[] {nodes.power(one(p.a(), rates, d), p.n())};
            case Value.Slope s -> {
                if (!fields.containsKey(s.field())) {
                    throw new Unreadable("no field is called " + s.field());
                }
                if (rates == null || !(s.at() instanceof Value.Name n) || !n.name().equals(particle + ".x")) {
                    throw new Unreadable("so far ∇" + s.field() + " is asked where the particle is: ∇" + s.field() + "(" + particle + ".x)");
                }
                roots = null;
                yield nodes.slope(call(s.field(), List.of(nodes.x(), nodes.y(), nodes.z()), d));
            }
            case Value.Call c -> {
                List<Integer> args = new ArrayList<>();
                for (Value a : c.args()) {
                    for (int part : many(a, rates, d)) {
                        args.add(part);
                    }
                }
                roots = null;
                yield new int[] {call(c.name(), args, d)};
            }
            case Value.Two t -> {
                int[] a = many(t.a(), rates, d);
                int[] b = many(t.b(), rates, d);
                yield switch (t.sign()) {
                    case '+', '-' -> {
                        if (a.length != b.length) {
                            throw new Unreadable("one number cannot be added to three");
                        }
                        int[] out = new int[a.length];
                        for (int i = 0; i < out.length; i++) {
                            out[i] = t.sign() == '+' ? nodes.add(a[i], b[i]) : nodes.sub(a[i], b[i]);
                        }
                        yield out;
                    }
                    case '*' -> {
                        if (a.length == 3 && b.length == 3) {
                            throw new Unreadable("so far three numbers are only multiplied by one");
                        }
                        yield a.length == 3 ? each(a, n -> nodes.mul(n, b[0])) : each(b, n -> nodes.mul(a[0], n));
                    }
                    default -> {
                        if (b.length == 3) {
                            throw new Unreadable("nothing can be divided by three numbers");
                        }
                        yield each(a, n -> nodes.div(n, b[0]));
                    }
                };
            }
            case Value.Rest r -> throw new Unreadable("… can only be added to so far, as in 2 x + …");
        };
    }

    private int one(Value v, int[] rates, int depth) {
        int[] n = many(v, rates, depth);
        if (n.length != 1) {
            throw new Unreadable("one number is needed there, and this is three");
        }
        return n[0];
    }

    private static int[] each(int[] a, java.util.function.IntUnaryOperator what) {
        return java.util.Arrays.stream(a).map(what).toArray();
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
        if (t.stream().anyMatch(k -> k.kind() == Kind.NAME && k.text().contains("."))) {
            return Reading.Kind.PARTICLE;
        }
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
            case FIELD -> {
                String name = t.get(0).text();
                Term term = new Term(id, Open.of(new Parser(t, 2, "" + id, names).wholeValue()));
                fields.get(name).add(term);
            }
            case PARTICLE -> particle(id, t, names);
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
                if (fields.containsKey(n.name())) {
                    if (!here.keySet().containsAll(POINT)) {
                        throw new Unreadable(n.name() + " is a field, which is one number only at a point");
                    }
                    yield call(n.name(), List.of(here.get("x"), here.get("y"), here.get("z")), d);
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
            case Value.Call c -> call(c.name(), c.args().stream().map(a -> value(a, here, d)).toList(), d);
            case Value.Triple t -> throw new Unreadable("one number is needed there, and this is three");
            case Value.Slope s -> throw new Unreadable("so far only a particle can ask for ∇" + s.field());
            case Value.Rest r -> throw new Unreadable("… can only be added to so far, as in 2 x + …");
        };
    }

    private int call(String name, List<Integer> args, int depth) {
        Function f = functions.get(name);
        if (f != null) {
            if (f.params().size() != args.size()) {
                throw new Unreadable(name + " takes " + f.params().size() + ", and has " + args.size());
            }
            Map<String, Integer> inside = new HashMap<>();
            for (int i = 0; i < args.size(); i++) {
                inside.put(f.params().get(i), args.get(i));
            }
            return value(f.body(), inside, depth);
        }
        if (fields.containsKey(name)) {
            throw new Unreadable(name + " cannot be read yet");
        }
        if (!Parser.FUNCTIONS.contains(name)) {
            throw new Unreadable("no function is called " + name);
        }
        if (args.size() != 1) {
            throw new Unreadable(name + " takes 1, and has " + args.size());
        }
        if (name.equals("sqrt") && roots != null && !nodes.neverBelowZero(args.get(0))) {
            roots.add(args.get(0));
            return nodes.of(Op.SQRT, nodes.max(args.get(0), nodes.constant(0)));
        }
        return nodes.of(Op.valueOf(name.toUpperCase(java.util.Locale.ROOT)), args.get(0));
    }
}
