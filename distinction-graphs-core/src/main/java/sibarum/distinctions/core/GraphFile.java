package sibarum.distinctions.core;

import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Joined;
import sibarum.distinctions.core.graph.Joined.Role;
import sibarum.distinctions.core.graph.Joined.Use;
import sibarum.distinctions.core.graph.Op;
import sibarum.distinctions.core.graph.Place;
import sibarum.distinctions.core.graph.Value;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A graph as text, a line for each thing in it, for people and other programs to read:
 *
 * <pre>
 * distinction-graph 1
 * name Golden pair
 * about Opening 1 and -1.
 * place 0 at 0.5 0.28 label one side
 * place 2 at 0.14 0.28 placed given 1 label sum
 * distinction 0 sides 0 1 + 2 × 3
 * exchanged 0
 * </pre>
 *
 * <p>A place that others were joined with has a line for each, the last to be last, and the file then begins with a
 * {@code 2}. Here place 0 was given 1, and took in a place that was given nothing and that distinction 3 closed to by +. What
 * that place had taken in itself follows, {@code within 1}, and what those had, {@code within 2}:
 *
 * <pre>
 * joined 0 before 1 uses 3+ was 7 at 0.5 0.5 label b
 * within 1 uses was 8 at 0.2 0.5 given 1 label c
 * </pre>
 *
 * <p>A place is {@code placed} when the person put it where it is. What a graph says is not in it: only what was given.
 */
final class GraphFile {

    private static final String FIRST = "distinction-graph 1";
    /** What one begins with when places in it were joined, which a version that only knows the first form refuses. */
    private static final String JOINED = "distinction-graph 2";

    private GraphFile() {
    }

    static String write(Sheet s) {
        StringBuilder out = new StringBuilder(s.graph().places().stream().allMatch(p -> p.joined().isEmpty()) ? FIRST : JOINED).append('\n');
        out.append("name ").append(s.name()).append('\n');
        if (!s.about().isEmpty()) {
            out.append("about ").append(s.about()).append('\n');
        }
        for (Place p : s.graph().places()) {
            place(out.append("place "), p);
            joined(out, p, 0);
        }
        for (Distinction d : s.graph().distinctions()) {
            out.append("distinction ").append(d.id()).append(" sides ").append(d.a()).append(' ').append(d.b());
            for (Op op : Op.values()) {
                d.closing(op).ifPresent(p -> out.append(' ').append(op.sign()).append(' ').append(p));
            }
            out.append('\n');
        }
        s.exchanged().stream().sorted().forEach(d -> out.append("exchanged ").append(d).append('\n'));
        return out.toString();
    }

    private static void place(StringBuilder out, Place p) {
        out.append(p.id()).append(" at ").append(p.x()).append(' ').append(p.y()).append(p.placed() ? " placed" : "");
        p.given().ifPresent(v -> out.append(" given ").append(v));
        out.append(" label ").append(p.label()).append('\n');
    }

    private static void joined(StringBuilder out, Place p, int depth) {
        for (Joined j : p.joined()) {
            out.append(depth == 0 ? "joined " + p.id() : "within " + depth);
            j.before().ifPresent(v -> out.append(" before ").append(v));
            out.append(" uses");
            j.uses().stream().sorted(Comparator.comparingInt(Use::distinction).thenComparing(Use::role))
                    .forEach(u -> out.append(' ').append(u.distinction()).append(u.role().sign()));
            place(out.append(" was "), j.was());
            joined(out, j.was(), depth + 1);
        }
    }

    /** One place taken in, while what it took in itself is still being read. */
    private record Taken(Joined joined, List<Taken> in) {

        static Taken read(String more) {
            int was = more.indexOf(" was ");
            int uses = more.indexOf("uses");
            if (uses < 0 || was < uses) {
                throw new IllegalArgumentException("a joined place is: joined 0 before 1 uses 3+ was 7 at 0.5 0.5 label b");
            }
            Optional<Value> before = Optional.empty();
            if (uses > 0) {
                before = more.startsWith("before ") ? Value.stored(more.substring("before ".length(), uses).strip()) : before;
                if (before.isEmpty()) {
                    throw new IllegalArgumentException("not a value");
                }
            }
            Set<Use> named = new HashSet<>();
            for (String u : more.substring(uses + "uses".length(), was).strip().split(" +")) {
                if (!u.isEmpty()) {
                    named.add(use(u));
                }
            }
            return new Taken(new Joined(place(more.substring(was + " was ".length())), before, named), new ArrayList<>());
        }

        private static Use use(String u) {
            int end = u.length() - 1;
            for (Role r : Role.values()) {
                if (r.sign().equals(u.substring(end))) {
                    return new Use(Integer.parseInt(u.substring(0, end)), r);
                }
            }
            throw new IllegalArgumentException(u + " is not a use");
        }

        Joined whole() {
            return new Joined(joined.was().taking(whole(in)), joined.before(), joined.uses());
        }

        static List<Joined> whole(List<Taken> all) {
            return all.stream().map(Taken::whole).toList();
        }
    }

    /** The graph {@code text} is, or an {@link IllegalArgumentException} that says what in it is not one. */
    static Sheet read(String key, String text) {
        List<String> lines = text.lines().map(String::strip).filter(l -> !l.isEmpty()).toList();
        if (lines.isEmpty() || !lines.get(0).equals(FIRST) && !lines.get(0).equals(JOINED)) {
            throw new IllegalArgumentException("it does not begin with \"" + FIRST + "\"");
        }
        String name = key;
        String about = "";
        List<Place> places = new ArrayList<>();
        List<Distinction> distinctions = new ArrayList<>();
        Set<Integer> exchanged = new HashSet<>();
        Map<Integer, List<Taken>> joined = new HashMap<>();
        // The places being read into, from the one in the graph inwards.
        List<List<Taken>> open = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            int space = line.indexOf(' ');
            String kind = space < 0 ? line : line.substring(0, space);
            String rest = space < 0 ? "" : line.substring(space + 1);
            try {
                switch (kind) {
                    case "name" -> name = rest;
                    case "about" -> about = rest;
                    case "place" -> places.add(place(rest));
                    case "distinction" -> distinctions.add(distinction(rest.split(" +")));
                    case "joined", "within" -> {
                        String[] w = rest.split(" +", 2);
                        int n = Integer.parseInt(w[0]);
                        boolean outer = kind.equals("joined");
                        Taken t = Taken.read(w[1]);
                        List<Taken> to = outer ? joined.computeIfAbsent(n, k -> new ArrayList<>()) : open.get(n);
                        to.add(t);
                        open.subList(outer ? 0 : n + 1, open.size()).clear();
                        if (outer) {
                            open.add(to);
                        }
                        open.add(t.in());
                    }
                    case "exchanged" -> exchanged.add(Integer.parseInt(rest));
                    default -> throw new IllegalArgumentException("nothing here is called " + kind);
                }
            } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
                throw new IllegalArgumentException("\"" + line + "\": " + e.getMessage(), e);
            }
        }
        if (places.stream().map(Place::id).distinct().count() < places.size()
                || distinctions.stream().map(Distinction::id).distinct().count() < distinctions.size()) {
            throw new IllegalArgumentException("two things in it have one number");
        }
        if (!places.stream().map(Place::id).collect(Collectors.toSet()).containsAll(joined.keySet())) {
            throw new IllegalArgumentException("something was joined with a place that is not here");
        }
        places.replaceAll(p -> p.taking(Taken.whole(joined.getOrDefault(p.id(), List.of()))));
        return new Sheet(key, name, about, new Graph(places, distinctions), exchanged);
    }

    private static Place place(String rest) {
        int label = rest.indexOf(" label ");
        String[] w = rest.substring(0, label < 0 ? rest.length() : label).split(" +", 5);
        if (label < 0 || !w[1].equals("at")) {
            throw new IllegalArgumentException("a place is: place 0 at 0.5 0.5 label a");
        }
        String more = w.length > 4 ? w[4].strip() : "";
        boolean placed = more.equals("placed") || more.startsWith("placed ");
        more = placed ? more.substring("placed".length()).strip() : more;
        Optional<Value> given = Optional.empty();
        if (!more.isEmpty()) {
            given = more.startsWith("given ") ? Value.stored(more.substring("given ".length()).strip()) : given;
            if (given.isEmpty()) {
                throw new IllegalArgumentException("not a value");
            }
        }
        return new Place(Integer.parseInt(w[0]), rest.substring(label + 7), given, fraction(w[2]), fraction(w[3]), placed);
    }

    private static float fraction(String s) {
        float f = Float.parseFloat(s);
        if (!(f >= 0 && f <= 1)) {
            throw new IllegalArgumentException(s + " is not on the canvas");
        }
        return f;
    }

    private static Distinction distinction(String[] w) {
        if (!w[1].equals("sides")) {
            throw new IllegalArgumentException("a distinction is: distinction 0 sides 0 1 + 2 × 3");
        }
        OptionalInt sum = OptionalInt.empty();
        OptionalInt product = OptionalInt.empty();
        for (int i = 4; i < w.length; i += 2) {
            OptionalInt place = OptionalInt.of(Integer.parseInt(w[i + 1]));
            if (w[i].equals(Op.PLUS.sign())) {
                sum = place;
            } else if (w[i].equals(Op.TIMES.sign())) {
                product = place;
            } else {
                throw new IllegalArgumentException(w[i] + " is not a way to close");
            }
        }
        return new Distinction(Integer.parseInt(w[0]), Integer.parseInt(w[2]), Integer.parseInt(w[3]), sum, product);
    }
}
