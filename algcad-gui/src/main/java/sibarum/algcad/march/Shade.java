package sibarum.algcad.march;

import sibarum.algcad.core.lang.Program;
import sibarum.atchung.Topic;

/** Make the shader for this shape ({@link Shades}). @param point whether a particle is seen with it */
public record Shade(Program.Shape shape, boolean point) {
    public static final Topic<Shade> TOPIC = Topic.edge(Shade.class);
}
