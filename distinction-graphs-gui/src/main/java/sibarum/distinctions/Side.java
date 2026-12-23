package sibarum.distinctions;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.icons.Icon;
import dev.vexelray.gui.widget.IconButton;

/**
 * A panel at one side of the window that folds to a strip. Its button is at the window's edge whether the panel is open
 * or folded, so the pointer that folds it is on what opens it again (the framework's {@code Rail} has the same rule).
 *
 * <p>What is in it keeps its width and is covered as the panel narrows, so no words are laid out again on the way.
 */
final class Side {

    /** How wide the strip is, and its button, in rem. */
    static final float STRIP = 3;
    static final float BUTTON = 2;
    /** What a focus ring needs round a field, inside what scrolls and would cut it off. */
    private static final float INSET = .4f;

    final Node node;
    private final Node inner;
    private final float wide;
    /** How open it is, 0 to 1, now and where it is coming from and going to. */
    private float open = 1;
    private float from = 1;
    private float to = 1;

    /**
     * @param right whether it is at the window's right edge, and its button at its own
     * @param first what is beside the button, which stays when the rest scrolls, so no scrollbar runs under the button
     */
    Side(Gui gui, String landmark, String name, float wide, boolean right, Node first, Node... children) {
        this.wide = wide;
        Node clear = gui.box().size(Length.rem(1.8f), Length.rem(1));
        Node head = gui.row().width(Length.FILL).padding(Length.ZERO, Length.rem(INSET)).scroll(false, false);
        Node rest = gui.column().width(Length.FILL).height(Length.grow(1)).padding(Length.rem(INSET)).gap(Length.rem(.7f))
                .alignItems(AlignItems.STRETCH).scroll(false, true).children(children);
        first.width(Length.grow(1));
        inner = gui.column().width(Length.rem(wide)).height(Length.FILL)
                .padding(Length.rem(1), Length.rem(1 - INSET)).gap(Length.rem(.3f)).alignItems(AlignItems.STRETCH)
                .scroll(false, false).children(right ? head.children(first, clear) : head.children(clear, first), rest);
        IconButton button = new IconButton(gui, Icon.SIDEBAR, name).name(landmark)
                .size(Length.rem(BUTTON), Length.rem(1.1f));
        gui.landmark(landmark, button.node());
        float edge = (STRIP - BUTTON) / 2;
        button.node().floatAt(right ? new Length.Less(Length.percent(100), Length.rem(BUTTON + edge)) : Length.rem(edge),
                Length.rem(.7f));
        node = gui.row().alignItems(AlignItems.STRETCH).width(Length.rem(wide)).height(Length.FILL).background(Role.CHROME).scroll(false, false).clip(true)
                .children(inner, button.node());
    }

    /** Be about to go where {@code open} says, and say whether that is anywhere else. */
    boolean set(boolean open) {
        from = this.open;
        to = open ? 1 : 0;
        if (from != to && to == 1) {
            inner.visible(true);
        }
        return from != to;
    }

    /** It is {@code t} of the way there. */
    void at(float t) {
        open = from + (to - from) * t;
        node.width(Length.rem(STRIP + (wide - STRIP) * open));
        inner.opacity(open);
    }

    /** It has got there. What is in a folded one goes, so that nothing in it can be pressed or tabbed to. */
    void rest() {
        if (open == 0) {
            inner.visible(false);
        }
    }

    float openness() {
        return open;
    }
}
