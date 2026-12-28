package sibarum.algcad.march;

import sibarum.algcad.core.lang.Program;
import sibarum.atchung.Topic;

/** Make the shader for this shape ({@link Shades}). */
public record Shade(Program.Shape shape) {
    public static final Topic<Shade> TOPIC = Topic.edge(Shade.class);
}
