package sibarum.algcad.march;

import sibarum.atchung.Topic;

import java.nio.charset.StandardCharsets;

/**
 * A shape's shader, ready for the graphics card.
 *
 * @param code the bytes of the SPIR-V, a character each: a message is of values that never change, which an array is not
 */
public record Shaded(Shade of, String code) {
    public static final Topic<Shaded> TOPIC = Topic.edge(Shaded.class);

    static Shaded of(Shade of, byte[] spirv) {
        return new Shaded(of, new String(spirv, StandardCharsets.ISO_8859_1));
    }

    byte[] spirv() {
        return code.getBytes(StandardCharsets.ISO_8859_1);
    }
}
