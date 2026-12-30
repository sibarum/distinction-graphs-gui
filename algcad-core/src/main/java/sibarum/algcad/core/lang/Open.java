package sibarum.algcad.core.lang;

import sibarum.algcad.core.lang.Parser.Value;

/**
 * What one line gives of a name that several lines make together.
 *
 * @param open whether it says {@code …}, which is what the lines before it come to. One that does not gives all of it
 */
record Open(Value value, boolean open) {

    static Open of(Value v) {
        return has(v) ? new Open(without(v), true) : new Open(v, false);
    }

    private static boolean has(Value v) {
        return switch (v) {
            case Value.Rest r -> true;
            case Value.Num n -> false;
            case Value.Name n -> false;
            case Value.Two t -> has(t.a()) || has(t.b());
            case Value.Minus m -> has(m.a());
            case Value.Power p -> has(p.a());
            case Value.Call c -> c.args().stream().anyMatch(Open::has);
            case Value.Triple t -> has(t.x()) || has(t.y()) || has(t.z());
            case Value.Slope s -> has(s.at());
        };
    }

    private static Value without(Value v) {
        if (v instanceof Value.Two t && (t.sign() == '+' || t.sign() == '-') && !(has(t.a()) && has(t.b()))) {
            if (t.a() instanceof Value.Rest) {
                return t.sign() == '+' ? t.b() : new Value.Minus(t.b());
            }
            if (t.b() instanceof Value.Rest && t.sign() == '+') {
                return t.a();
            }
            if (has(t.a())) {
                return new Value.Two(t.sign(), without(t.a()), t.b());
            }
        }
        throw new Unreadable("… can only be added to so far, as in 2 x + …");
    }
}
