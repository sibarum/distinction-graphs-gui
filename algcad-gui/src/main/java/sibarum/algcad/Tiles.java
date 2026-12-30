package sibarum.algcad;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.ImageRegion;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.Feed;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.input.ClaimScope;
import dev.vexelray.gui.core.input.CursorShape;
import dev.vexelray.gui.core.input.InteractionState;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.core.style.Shape;
import sibarum.algcad.StyleMessages.Chosen;
import sibarum.algcad.core.Style;
import sibarum.atchung.Sender;
import sibarum.tactroller.api.Key;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** The styles, a picture of each, three beside each other, and what the one chosen is good for. The pictures are all of the hollow ball. */
final class Tiles {

    private static final int BESIDE = 3;
    private static final Length SMALL = Length.rem(.8f);

    private final Gui gui;
    private final Node node;
    private final Map<Style, Node> tiles = new EnumMap<>(Style.class);
    private final Node name;
    private final Node says;
    private Style chosen;

    Tiles(Gui gui, Style chosen) {
        this.gui = gui;
        Feed pictures = Sheet.read();
        node = gui.column().width(Length.FILL).gap(Length.rem(.5f)).alignItems(AlignItems.STRETCH).scroll(false, false);
        Style[] all = Style.values();
        for (int i = 0; i < all.length; i += BESIDE) {
            Node row = gui.row().width(Length.FILL).gap(Length.rem(.4f)).scroll(false, false);
            for (int j = i; j < i + BESIDE; j++) {
                row.append(j < all.length ? tile(all[j], pictures) : gui.box().width(Length.grow(1)).height(Length.rem(1)));
            }
            node.append(row);
        }
        name = gui.text("").fontWeight(600).textColor(Role.INK).width(Length.FILL);
        says = gui.text("").textSize(Length.rem(.875f)).textColor(Role.DIM).width(Length.FILL).wordWrap(true);
        gui.landmark(Landmarks.STYLE_NAME, name);
        gui.landmark(Landmarks.STYLE_SAYS, says);
        node.append(gui.column().width(Length.FILL).gap(Length.rem(.2f)).padding(Length.rem(.3f), Length.ZERO)
                .alignItems(AlignItems.STRETCH).scroll(false, false).children(name, says));
        show(chosen);
    }

    Node node() {
        return node;
    }

    Node tile(Style style) {
        return tiles.get(style);
    }

    Style chosen() {
        return chosen;
    }

    private Node tile(Style style, Feed pictures) {
        Node picture = gui.box().width(Length.FILL).height(Length.rem(4)).corner(Length.rem(.4f)).hitInert(true)
                .image(pictures, ImageRegion.cell(style.ordinal(), Style.values().length, 1));
        Node tile = gui.column().role("togglebutton").width(Length.grow(1)).padding(Length.rem(.2f)).gap(Length.rem(.25f))
                .alignItems(AlignItems.STRETCH).corner(Length.rem(.55f)).background(Role.RAISED).border(Shape.HAIRLINE, Role.LINE)
                .scroll(false, false).children(picture, gui.text(style.label).textSize(SMALL).textColor(Role.INK)
                        .wordWrap(false).hitInert(true));
        String landmark = Landmarks.STYLE + style.name().toLowerCase(Locale.ROOT);
        tile.name(landmark);
        gui.landmark(landmark, tile);
        gui.focusable(tile, true);
        gui.cursor(tile, CursorShape.POINTER);
        gui.hear(tile, NodeEvent.STATE, state -> tile.background(state == InteractionState.NORMAL ? Role.RAISED : Role.SELECTION.at(state)));
        tiles.put(style, tile);
        return tile;
    }

    void says(Sender<Chosen> to) {
        tiles.forEach((style, tile) -> {
            Chosen message = new Chosen(style);
            gui.hear(tile, NodeEvent.CLICK, e -> to.send(message));
            gui.claim(tile, Shortcut.of(Key.ENTER), ClaimScope.FOCUSED, to, message);
            gui.claim(tile, Shortcut.of(Key.SPACE), ClaimScope.FOCUSED, to, message);
        });
    }

    void show(Style style) {
        chosen = style;
        tiles.forEach((s, tile) -> tile.border(Length.dp(2), s == style ? Look.CHOSEN : Role.LINE));
        name.text(style.label);
        says.text(style.says);
    }
}
