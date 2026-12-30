package sibarum.algcad;

import dev.vexelray.canvas.Color;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Oklab;
import dev.vexelray.gui.core.style.Palette;
import dev.vexelray.gui.core.style.Relief;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.core.style.Shading;
import dev.vexelray.gui.core.style.Theme;
import dev.vexelray.gui.core.style.Type;

/**
 * The one look: nearly black, with a violet cast, so that the picture is the brightest thing in the window. What a name
 * does has a colour of its own, as in the wireframes.
 */
final class Look {

    private static final Oklab PAGE = Oklab.polar(0.1150, 0.0200, -70);
    private static final Oklab INK = Oklab.polar(0.8900, 0.0350, -60);
    private static final Oklab ACCENT = Oklab.polar(0.8100, 0.1500, 170);
    private static final Oklab ACTION = Oklab.polar(0.4300, 0.1200, -68);
    private static final Oklab DANGER = Oklab.polar(0.6600, 0.1900, 32);
    private static final Oklab DEPTH = Oklab.polar(0.0500, 0.0100, -70);

    static final Theme DARK = Theme.of(new Palette(PAGE, 0.0330, INK, 0.190, ACCENT, ACTION, DANGER, DEPTH, 0.60),
            Shading.ON_DARK, Relief.STANDARD, true, false)
            .type(Type.STANDARD.withBody(Length.rem(1f)).withSmall(Length.rem(.875f)));

    /** The name of a shape. */
    static final Role SHAPE = Role.ACCENT;
    private static final Color ORANGE = Oklab.polar(0.7300, 0.1500, 50).toColor();
    private static final Color BLUE = Oklab.polar(0.7000, 0.1400, -100).toColor();
    /** The name of a number. */
    static final Role NUMBER = p -> ORANGE;
    /** The name of a function. */
    static final Role FUNCTION = p -> BLUE;

    private static final Color GOLD = Oklab.polar(0.8600, 0.1300, 85).toColor();
    /** What a particle has. It is drawn in this colour too. */
    static final Role PARTICLE = p -> GOLD;

    private static final Color AMBER = Oklab.polar(0.8100, 0.1700, 75).toColor();
    /** Round the one of several that is chosen. */
    static final Role CHOSEN = p -> AMBER;

    private Look() {
    }
}
