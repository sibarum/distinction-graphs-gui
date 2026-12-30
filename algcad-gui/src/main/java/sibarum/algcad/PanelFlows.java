package sibarum.algcad;

import dev.vexelray.gui.widget.SplitPane;
import dev.vexelray.runtime.api.Flow;
import dev.vexelray.runtime.api.Flows;
import dev.vexelray.runtime.api.Retrigger;
import sibarum.algcad.core.PanelMessages.KeepWidth;
import sibarum.algcad.core.Widths;

/** What the person does with the panels beside the picture. */
@Flows
final class PanelFlows {

    static final String LEFT = DrawingFlows.MAIN + Landmarks.PANEL_LEFT;
    static final String RIGHT = DrawingFlows.MAIN + Landmarks.PANEL_RIGHT;

    private PanelFlows() {
    }

    /** <b>The lines' panel is let go of</b>, wider or narrower: that is kept. A flow for each, since a newer run cuts the last. */
    static Flow resizingLeft() {
        return Flow.on(SplitPane.Resized.class, LEFT)
                .then(SplitPane.Resized.class, Flow.decide(PanelFlows::keep))
                .then(KeepWidth.class, Flow.work(Widths.class))
                .retrigger(Retrigger.RESTART);
    }

    /** <b>And the tools'.</b> */
    static Flow resizingRight() {
        return Flow.on(SplitPane.Resized.class, RIGHT)
                .then(SplitPane.Resized.class, Flow.decide(PanelFlows::keep))
                .then(KeepWidth.class, Flow.work(Widths.class))
                .retrigger(Retrigger.RESTART);
    }

    static KeepWidth keep(SplitPane.Resized r) {
        return new KeepWidth(r.split().substring(DrawingFlows.MAIN.length()), r.dp());
    }
}
