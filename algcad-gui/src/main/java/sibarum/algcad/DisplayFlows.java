package sibarum.algcad;

import dev.vexelray.runtime.api.Flow;
import dev.vexelray.runtime.api.Flows;
import dev.vexelray.runtime.api.Retrigger;
import sibarum.algcad.StyleMessages.Chosen;
import sibarum.algcad.core.DisplayMessages.KeepStyle;
import sibarum.algcad.core.Styles;
import sibarum.algcad.march.Shade;
import sibarum.algcad.march.Shaded;
import sibarum.algcad.march.Shades;

/** What the person does with how the drawing is shown, which changes nothing in it: the drafter hears none of this. */
@Flows
final class DisplayFlows {

    private DisplayFlows() {
    }

    /** <b>A style is chosen</b>: its tile says so at once, and the last picture stays until the shader is there. */
    static Flow styling() {
        return Flow.on(Chosen.class)
                .then(Chosen.class, Flow.read(View.class, DisplayFlows::styled))
                .then(Shade.class, Flow.work(Shades.class))
                .then(Shaded.class, Flow.tell(View.class, DrawingFlows::put))
                .retrigger(Retrigger.MANY);
    }

    /** <b>And kept</b>, one at a time, since jobs keep no order and the last one chosen is to be the last written. */
    static Flow keeping() {
        return Flow.on(Chosen.class)
                .then(Chosen.class, Flow.decide(DisplayFlows::keep))
                .then(KeepStyle.class, Flow.work(Styles.class))
                .queue(64);
    }

    static Shade styled(View view, Chosen c) {
        return view.styled(c.style());
    }

    static KeepStyle keep(Chosen c) {
        return new KeepStyle(c.style());
    }
}
