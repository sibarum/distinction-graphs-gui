package sibarum.algcad;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.widget.SplitPane;

/**
 * The picture between two panels, each as wide as the person drags it. The picture always keeps a share of the width: a drag
 * stops there, and in a window made too narrow for the panels both give way, until there is room for them again.
 */
final class Sides {

    /** The most of the width the two panels may have. */
    private static final float MOST = .75f;
    /** Past this they give way. A little more than {@link #MOST}, which a drag may reach with the dividers beside it. */
    private static final float TOO_MUCH = .77f;

    /** A panel's split, and the size it is to have when there is room. */
    private static final class Side {
        final SplitPane split;
        private Length wanted;
        private float given;

        Side(SplitPane split, Length wanted) {
            this.split = split;
            this.wanted = wanted;
            give(wanted);
        }

        void give(Length size) {
            split.size(size);
            given = split.sizeDp();
        }

        void giveWay(float share) {
            if (split.sizeDp() != given) {
                wanted = Length.dp(split.sizeDp());   // dragged since
            }
            give(Length.percent(share * 100));
        }

        void comeBack() {
            if (split.sizeDp() == given) {
                give(wanted);
            }
        }
    }

    private final Node left;
    private final Node right;
    private final Side first;
    private final Side second;
    /** How wide the two were together when they gave way, or 0 while they have not. */
    private float before;

    Sides(Gui gui, Node left, Length leftWidth, Length leftLeast, Node picture, Node right, Length rightWidth, Length rightLeast) {
        this.left = left;
        this.right = right;
        second = new Side(new SplitPane(gui, SplitPane.Orientation.SIDE_BY_SIDE, picture, right)
                .sized(SplitPane.Pane.SECOND).minSecond(rightLeast).name(Landmarks.PANEL_RIGHT), rightWidth);
        first = new Side(new SplitPane(gui, SplitPane.Orientation.SIDE_BY_SIDE, left, second.split.node())
                .minFirst(leftLeast).name(Landmarks.PANEL_LEFT), leftWidth);
        node().height(Length.grow(1));
        gui.hear(node(), NodeEvent.RESIZE, l -> fit());
        gui.hear(left, NodeEvent.RESIZE, l -> fit());
        gui.hear(right, NodeEvent.RESIZE, l -> fit());
    }

    Node node() {
        return first.split.node();
    }

    private void fit() {
        if (!node().layout().present() || !left.layout().present() || !right.layout().present()) {
            return;
        }
        float all = node().layout().rect().w();
        float l = left.layout().rect().w();
        float r = right.layout().rect().w();
        if (all <= 0 || l <= 0 || r <= 0 || l >= all) {
            return;
        }
        // What each divider leaves on its far side: the picture's share, and for the left one the right panel too. In vw, which a
        // split reads as its own width; a percent it reads as nothing.
        first.split.minSecond(Length.vw((r / all + 1 - MOST) * 100));
        second.split.minFirst(Length.vw((1 - MOST) * all / (all - l) * 100));
        if (l + r > TOO_MUCH * all) {
            before = Math.max(before, l + r);
            float share = MOST * l / (l + r);
            first.giveWay(share);
            second.giveWay(MOST * r / (l + r) / (1 - share));
        } else if (before > 0 && before <= MOST * all) {
            before = 0;
            first.comeBack();
            second.comeBack();
        }
    }
}
