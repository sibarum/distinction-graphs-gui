package sibarum.distinctions;

import dev.vexelray.gui.core.layout.Length;

/**
 * The two faces, the type scale, and the gutters.
 *
 * <h2>Type is rem; gutters are dp</h2>
 *
 * <p>That is the framework's rule and it decides what zoom does. {@code rem} grows with the user's zoom because it
 * is proportional to text; {@code dp} does not, because tripling the frame around content you zoomed in to read
 * means seeing less of it. Getting this backwards is not a subtle bug -- it is an application whose zoom makes the
 * window emptier.
 *
 * <h2>The faces are the atlas's, not yours</h2>
 *
 * <p>The framework's text atlas is baked at build time from the fonts in {@code vexelray-text}, so face 0 and face
 * 1 are whatever it shipped -- a sans and a mono -- and so is which characters each has. The sans has General
 * Punctuation and not Geometric Shapes; the symbol and maths faces behind it have √ and ⇄. A character none has is the
 * missing-glyph box, so check the charset in {@code vexelray-text}'s pom before reaching for a symbol.
 */
final class Type {

    /** Face 0: the sans. Everything here. */
    static final int UI = 0;

    // ------------------------------------------------------------------ type

    /**
     * What the framework's own widgets go by, in both looks: a button's words are .8 of the body. A little over the
     * framework's, as ours are, so that nobody has to zoom in to read this on a laptop.
     */
    static final dev.vexelray.gui.core.style.Type WIDGETS = dev.vexelray.gui.core.style.Type.STANDARD
            .withBody(Length.rem(1.1f)).withSmall(Length.rem(0.875f));

    /** A place's value, on its card and in the field that gives it. */
    static final Length VALUE = Length.rem(1.3f);

    /** What the graph, or the pick, is called. */
    static final Length TITLE = Length.rem(1.4f);

    /** A sentence. */
    static final Length BODY = Length.rem(1f);

    /** A card's label. */
    static final Length TINY = Length.rem(0.8125f);

    /** A heading, a note. */
    static final Length SMALL = Length.rem(0.875f);

    private Type() {
    }
}
