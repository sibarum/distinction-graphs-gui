package sibarum.distinctions.core.graph;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * A place that was made one with another, kept by the one that stayed, so that parting them gives back what there was.
 *
 * @param was    the place as it was, with what it had taken in itself
 * @param before what the one that stayed was given before
 * @param uses   where distinctions named {@code was}
 */
public record Joined(Place was, Optional<Value> before, Set<Use> uses) {

    /** What a place can be to a distinction. */
    public enum Role {
        A("a") {
            @Override
            OptionalInt in(Distinction d) {
                return OptionalInt.of(d.a());
            }
        },
        B("b") {
            @Override
            OptionalInt in(Distinction d) {
                return OptionalInt.of(d.b());
            }
        },
        PLUS(Op.PLUS.sign()) {
            @Override
            OptionalInt in(Distinction d) {
                return d.sum();
            }
        },
        TIMES(Op.TIMES.sign()) {
            @Override
            OptionalInt in(Distinction d) {
                return d.product();
            }
        };

        private final String sign;

        Role(String sign) {
            this.sign = sign;
        }

        public String sign() {
            return sign;
        }

        /** The place that is this to {@code d}, if one is. */
        abstract OptionalInt in(Distinction d);
    }

    /** One naming of a place: by which distinction, and as what. */
    public record Use(int distinction, Role role) {
    }

    public Joined {
        uses = Set.copyOf(uses);
    }

    /** What the two were given between them, once they were one. */
    Optional<Value> after() {
        return before.or(was::given);
    }

    /** This, without the uses that are not in {@code still}: what has been removed since does not come back. */
    Joined within(Collection<Use> still) {
        return new Joined(was.taking(within(was.joined(), still)), before,
                Set.copyOf(uses.stream().filter(still::contains).toList()));
    }

    static List<Joined> within(List<Joined> all, Collection<Use> still) {
        return all.stream().map(j -> j.within(still)).toList();
    }
}
