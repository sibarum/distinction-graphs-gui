package sibarum.algcad.march;

import sibarum.algcad.core.lang.Program;
import sibarum.atchung.Topic;

import java.nio.charset.StandardCharsets;

/**
 * A shape's shader, ready for the graphics card.
 *
 * @param code the bytes of the SPIR-V, a character each: a message is of values that never change, which an array is not
 */
public record Shaded(Program.Shape shape, String code) {
    public static final Topic<Shaded> TOPIC = Topic.edge(Shaded.class);

    static Shaded of(Program.Shape shape, byte[] spirv) {
        return new Shaded(shape, new String(spirv, StandardCharsets.ISO_8859_1));
    }

    byte[] spirv() {
        return code.getBytes(StandardCharsets.ISO_8859_1);
    }
}
