package sibarum.distinctions;

import dev.vexelray.canvas.Color;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.input.ClaimScope;
import dev.vexelray.gui.core.input.DragEvent;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.LayoutEnums.Justify;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Paint;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.core.text.Ellipsis;
import dev.vexelray.gui.draw.Sketch;
import sibarum.atchung.Sender;
import sibarum.distinctions.CanvasMessages.Dragged;
import sibarum.distinctions.CanvasMessages.Dropped;
import sibarum.distinctions.CanvasMessages.Tapped;
import sibarum.distinctions.core.Board;
import sibarum.distinctions.core.Board.Leg;
import sibarum.distinctions.core.Board.Standing;
import sibarum.distinctions.core.Board.Way;
import sibarum.distinctions.core.Board.Wire;
import sibarum.distinctions.core.BoardMessages.At;
import sibarum.distinctions.core.Picked;
import sibarum.distinctions.core.graph.Distinction;
import sibarum.distinctions.core.graph.Place;
import sibarum.distinctions.core.graph.Spots;
import sibarum.kronometer.Dur;
import sibarum.kronometer.anim.Ease;
import sibarum.kronometer.anim.Motion;
import sibarum.kronometer.anim.Tween;
import sibarum.tactroller.api.Key;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;

/**
 * The graph, drawn. A place is a card, a distinction is the round joint its wires meet at, and both are nodes, so they
 * are pressed, focused, themed and found by automation like anything else. The wires are one picture under them.
 *
 * <h2>One motion moves all of it</h2>
 *
 * <p>The framework would slide a card that layout moved, and the wires, being a picture, would not follow. So the canvas
 * moves its own children ({@code childMotion(false)}): everything drawn has numbers it is at and numbers it is going to,
 * and {@link #show} gives one motion that takes them all from one to the other, wires and cards from the same numbers in
 * the same frame. Cut short, it leaves them where they had got to, which is where the next one starts. Colours and words
 * are the framework's to fade, as everywhere.
 */
final class Canvas {

    private static final Dur GLIDE = Dur.ms(320);
    private static final Dur FRAME = Dur.ms(8);

    /** A card's size, and a joint's across, in rem. */
    private static final float CARD_W = 8.6f;
    private static final float CARD_H = 3.6f;
    private static final float JOINT = 1.7f;

    /** How far, in px, a press may wander and still be a tap. */
    private static final float WANDER = 4;

    /** What something the pick is not about is faded to. */
    private static final float ASIDE = .3f;

    /** Numbers on their way from one set to another. */
    private static final class Going {
        final float[] now;
        private float[] from;
        private float[] to;

        Going(float... at) {
            now = at;
            from = at.clone();
            to = at.clone();
        }

        void to(float... goal) {
            from = now.clone();
            to = goal;
        }

        void at(float t) {
            for (int i = 0; i < now.length; i++) {
                now[i] = from[i] + (to[i] - from[i]) * t;
            }
        }
    }

    /** A place's card. {@code going}: x, y, opacity. */
    private static final class Card {
        final Node node;
        final Node label;
        final Node kind;
        final Node value;
        final Going going;
        boolean leaving;

        Card(Node node, Node label, Node kind, Node value, At at) {
            this.node = node;
            this.label = label;
            this.kind = kind;
            this.value = value;
            this.going = new Going(at.x(), at.y(), 0);
        }

        At at() {
            return new At(going.now[0], going.now[1]);
        }
    }

    /** A distinction's joint, in the middle of its cards. {@code going}: x, y, opacity. */
    private static final class Joint {
        final Node node;
        Distinction distinction;
        final Going going;
        boolean leaving;

        Joint(Node node, Distinction distinction, At at) {
            this.node = node;
            this.distinction = distinction;
            this.going = new Going(at.x(), at.y(), 0);
        }
    }

    /** A wire. {@code going}: opacity, how much a value goes out along it, how much in, how lit, how much it clashes, and how far it
     * bows as a part of its length: 0 but where two join the same two things. */
    private static final class Line {
        Joint joint;
        final String card;
        Leg leg;
        final Going going;
        boolean leaving;

        Line(Joint joint, String card, Leg leg, float bow) {
            this.joint = joint;
            this.card = card;
            this.leg = leg;
            this.going = new Going(0, 0, 0, 0, 0, bow);
        }
    }

    private final Gui gui;
    private final Node stage;
    private final Node wires;
    private final Map<String, Card> cards = new LinkedHashMap<>();
    private final Map<String, Joint> joints = new LinkedHashMap<>();
    private final Map<String, Line> lines = new LinkedHashMap<>();
    private Sender<Tapped> tapped;
    private Sender<Dragged> dragged;
    private Sender<Dropped> dropped;
    /** The canvas's size and a card's, px, as they were last laid out. */
    private float w;
    private float h;
    private float cardW;
    private float cardH;
    /** The key of the graph shown. */
    private String shown = "";
    /** Which of the motions given is the last. */
    private long newest;

    Canvas(Gui gui) {
        this.gui = gui;
        Node ground = gui.box().floatAt(Length.ZERO, Length.ZERO).size(Length.percent(100), Length.percent(100));
        gui.hear(ground, NodeEvent.CLICK, c -> tapped.send(new Tapped(gui.address(Landmarks.CANVAS), Picked.NOTHING)));
        wires = gui.box().floatAt(Length.ZERO, Length.ZERO).size(Length.percent(100), Length.percent(100))
                .hitInert(true);
        stage = gui.box().width(Length.FILL).height(Length.grow(1)).scroll(false, false).clip(true).childMotion(false)
                .children(ground, wires);
        gui.landmark(Landmarks.CANVAS, stage);
        gui.hear(stage, NodeEvent.RESIZE, layout -> {
            w = layout.rect().w();
            h = layout.rect().h();
            draw();
        });
    }

    Node node() {
        return stage;
    }

    /** Where to say what the person does here. Once, before there is anything on the canvas to do it to. */
    void says(Sender<Tapped> tapped, Sender<Dragged> dragged, Sender<Dropped> dropped) {
        this.tapped = tapped;
        this.dragged = dragged;
        this.dropped = dropped;
    }

    // ------------------------------------------------------------------ showing a board

    /** Set everything off for {@code b}, and give the motion that gets it there. */
    Motion show(Board b) {
        String of = b.key();
        Set<Integer> litPlaces = b.litPlaces();
        Set<Integer> litDistinctions = b.litDistinctions();
        // While the other of two places is being picked, every place is one it could be.
        boolean aside = b.picked().kind() != Picked.Kind.NOTHING && b.joining().isEmpty();
        boolean same = of.equals(shown);
        shown = of;
        cards.values().forEach(c -> c.leaving = true);
        joints.values().forEach(j -> j.leaving = true);
        lines.values().forEach(l -> l.leaving = true);

        for (Place p : b.graph().places()) {
            Card c = cards.computeIfAbsent(Landmarks.place(of, p.id()), name -> card(name, p, same ? origin(b, p) : at(p)));
            c.leaving = false;
            c.going.to(p.x(), p.y(), aside && !litPlaces.contains(p.id()) ? ASIDE : 1);
            dress(c, b, p);
        }
        for (Distinction d : b.graph().distinctions()) {
            Joint j = joints.computeIfAbsent(Landmarks.distinction(of, d.id()), name -> joint(name, d, of));
            j.leaving = false;
            j.distinction = d;
            At goal = middle(d, p -> at(b.graph().place(p)));
            j.going.to(goal.x(), goal.y(), aside && !litDistinctions.contains(d.id()) ? ASIDE : 1);
            boolean clash = b.clashesAt(d.id());
            boolean choice = b.solution().choices().contains(d.id());
            boolean here = b.picked().equals(Picked.distinction(d.id()));
            j.node.name("{" + b.graph().place(d.a()).label() + ", " + b.graph().place(d.b()).label() + "}"
                    + (clash ? ", does not hold" : choice ? ", either way round" : ""));
            j.node.text(clash ? "!" : choice ? "⇄" : b.solution().beyond().contains(d.id()) ? "?" : "")
                    .textColor(clash ? Role.DANGER : Look.EMPHASIS)
                    .background(here ? Role.SELECTION : Role.RAISED)
                    .border(Length.dp(2), clash ? Role.DANGER : here ? Role.INK : choice ? Look.EMPHASIS : Role.EDGE);
        }
        Map<String, Integer> pairs = new HashMap<>();
        List<Wire> all = b.wires();
        all.forEach(x -> pairs.merge(x.distinction() + "-" + x.place(), 1, Integer::sum));
        Map<String, Integer> seen = new HashMap<>();
        for (Wire x : all) {
            String pair = x.distinction() + "-" + x.place();
            int nth = seen.merge(pair, 1, Integer::sum) - 1;
            float bow = (nth - (pairs.get(pair) - 1) / 2f) * .32f;
            Line l = lines.computeIfAbsent(of + "/" + pair + "/" + nth, key -> new Line(
                    joints.get(Landmarks.distinction(of, x.distinction())), Landmarks.place(of, x.place()), x.leg(), bow));
            l.leaving = false;
            l.joint = joints.get(Landmarks.distinction(of, x.distinction()));
            l.leg = x.leg();
            boolean clash = x.leg() != Leg.SIDE && b.clashesAt(x.distinction()) && b.clashes(x.place());
            boolean lit = b.lit(x);
            l.going.to(aside && !lit ? ASIDE : 1, x.way() == Way.OUT ? 1 : 0, x.way() == Way.IN ? 1 : 0, lit ? 1 : 0,
                    clash ? 1 : 0, bow);
        }
        cards.values().stream().filter(c -> c.leaving).forEach(c -> c.going.to(c.going.now[0], c.going.now[1], 0));
        joints.values().stream().filter(j -> j.leaving).forEach(j -> j.going.to(j.going.now[0], j.going.now[1], 0));
        lines.values().stream().filter(l -> l.leaving).forEach(l -> l.going.to(0, 0, 0, 0, 0, l.going.now[5]));
        glide(0);
        long mine = ++newest;
        return () -> {
            // A run that RESTART cuts leaves its motion playing (docs/framework-notes.md, FN-1): only the newest moves anything.
            Tween.run(GLIDE, FRAME, Ease.OUT_CUBIC, t -> {
                if (mine == newest) {
                    glide(t);
                }
            });
            if (mine != newest) {
                return;
            }
            glide(1);
            clear();
        };
    }

    private void glide(double t) {
        float at = (float) t;
        cards.values().forEach(c -> c.going.at(at));
        joints.values().forEach(j -> j.going.at(at));
        lines.values().forEach(l -> l.going.at(at));
        draw();
    }

    /** What was leaving has left. */
    private void clear() {
        lines.values().removeIf(l -> l.leaving);
        for (Iterator<Card> i = cards.values().iterator(); i.hasNext(); ) {
            Card c = i.next();
            if (c.leaving) {
                c.node.remove();
                i.remove();
            }
        }
        for (Iterator<Joint> i = joints.values().iterator(); i.hasNext(); ) {
            Joint j = i.next();
            if (j.leaving) {
                j.node.remove();
                i.remove();
            }
        }
    }

    /** A held place is here now, whatever it was on its way to. */
    void drag(int place, At at) {
        Card held = cards.get(Landmarks.place(shown, place));
        if (held == null || held.leaving) {
            return;
        }
        put(held.going, at);
        for (Joint j : joints.values()) {
            if (!j.leaving && j.distinction.places().contains(place)) {
                put(j.going, middle(j.distinction, p -> cards.get(Landmarks.place(shown, p)).at()));
            }
        }
        draw();
    }

    /** {@code g} is here now, whatever it was on its way to. */
    private static void put(Going g, At at) {
        g.to[0] = g.from[0] = g.now[0] = at.x();
        g.to[1] = g.from[1] = g.now[1] = at.y();
    }

    /** Every card on the canvas, those still leaving included, by its landmark, and where it is now. */
    Map<String, At> places() {
        Map<String, At> out = new LinkedHashMap<>();
        cards.forEach((name, c) -> out.put(name, new At(c.going.now[0], c.going.now[1])));
        return out;
    }

    // ------------------------------------------------------------------ the nodes

    private Card card(String name, Place p, At from) {
        Node label = gui.text(p.label()).textSize(Type.TINY).textColor(Role.DIM).width(Length.grow(1))
                .ellipsis(Ellipsis.END);
        Node kind = gui.text("").textSize(Type.TINY);
        Node value = gui.text("").textSize(Type.VALUE).font(Type.UI).width(Length.FILL).ellipsis(Ellipsis.END);
        Node node = gui.column().size(Length.rem(CARD_W), Length.rem(CARD_H)).padding(Length.rem(.4f), Length.rem(.65f))
                .gap(Length.rem(.15f)).justify(Justify.CENTER).alignItems(AlignItems.STRETCH).corner(Length.rem(.5f))
                .scroll(false, false).role("button").opacity(0)
                .children(gui.row().gap(Length.rem(.4f)).alignItems(AlignItems.CENTER).children(label, kind), value);
        Card c = new Card(node, label, kind, value, from);
        heard(node, name, Picked.place(p.id()), c.going);
        gui.hear(node, NodeEvent.RESIZE, layout -> {
            // Every card is one size, which zoom changes and the canvas's own size does not say.
            if (layout.rect().w() != cardW || layout.rect().h() != cardH) {
                cardW = layout.rect().w();
                cardH = layout.rect().h();
                draw();
            }
        });
        stage.append(node);
        return c;
    }

    private Joint joint(String name, Distinction d, String key) {
        Node node = gui.text("").size(Length.rem(JOINT), Length.rem(JOINT)).corner(Length.rem(JOINT / 2))
                .textSize(Type.SMALL).align(dev.vexelray.text.TextLayout.HAlign.CENTER, dev.vexelray.text.TextLayout.VAlign.MIDDLE)
                .role("button").opacity(0);
        heard(node, name, Picked.distinction(d.id()), null);
        stage.append(node);
        return new Joint(node, d, middle(d, p -> cards.get(Landmarks.place(key, p)).at()));
    }

    /** Say what is done to {@code node}: a tap, Enter, and where a place that can be dragged ({@code going}) is taken. */
    private void heard(Node node, String name, Picked what, Going going) {
        String address = gui.address(name);
        gui.landmark(name, node);
        gui.focusable(node, true);
        gui.claim(node, Shortcut.of(Key.ENTER), ClaimScope.FOCUSED, tapped, new Tapped(address, what));
        float[] press = new float[4];
        boolean[] moved = new boolean[1];
        gui.hear(node, NodeEvent.DRAG, d -> {
            if (d.phase() == DragEvent.Phase.START) {
                press[0] = d.x();
                press[1] = d.y();
                press[2] = going == null ? 0 : going.now[0];
                press[3] = going == null ? 0 : going.now[1];
                moved[0] = false;
                return;
            }
            moved[0] |= Math.hypot(d.x() - press[0], d.y() - press[1]) > WANDER;
            if (moved[0] && going != null) {
                At at = new At(within(press[2] + (d.x() - press[0]) / w, cardW / w),
                        within(press[3] + (d.y() - press[1]) / h, cardH / h));
                if (d.phase() == DragEvent.Phase.END) {
                    dropped.send(new Dropped(address, what.id(), at));
                } else {
                    dragged.send(new Dragged(address, what.id(), at));
                }
            } else if (d.phase() == DragEvent.Phase.END && !moved[0]) {
                tapped.send(new Tapped(address, what));
            }
        });
    }

    /** {@code v}, with something {@code size} across kept on the canvas. */
    private static float within(float v, float size) {
        return Math.max(size / 2, Math.min(1 - size / 2, v));
    }

    private void dress(Card c, Board b, Place p) {
        Standing s = b.standing(p.id());
        boolean clash = b.clashes(p.id());
        boolean here = b.picked().equals(Picked.place(p.id()));
        Role tone = clash ? Role.DANGER : tone(s);
        c.value.text(b.value(p.id())).textColor(s == Standing.OPEN ? Role.FAINT : Role.INK);
        c.label.text(p.label());
        c.kind.text(clash ? "does not hold" : s.word()).textColor(clash ? Role.DANGER : s == Standing.OPEN ? Role.DIM : tone);
        // Given is a filled card, computed an outlined one: told apart without the colour, and by the word as well.
        c.node.background(s == Standing.GIVEN ? Look.GIVEN_FILL : here ? Role.RAISED : Role.PAGE)
                .border(Length.dp(here ? 3 : 1.5f), tone);
        c.node.name(p.label() + ", " + (clash ? "does not hold, " : "") + s.word() + ", " + b.value(p.id()));
    }

    static Role tone(Standing s) {
        return switch (s) {
            case GIVEN -> Role.ACCENT;
            case COMPUTED -> Role.SUCCESS;
            case EITHER -> Look.EMPHASIS;
            case OPEN -> Role.EDGE;
        };
    }

    // ------------------------------------------------------------------ drawing

    /** Put every node where its numbers say, and draw the wires between them. */
    private void draw() {
        for (Card c : cards.values()) {
            c.node.floatAt(middle(c.going.now[0], CARD_W), middle(c.going.now[1], CARD_H)).opacity(c.going.now[2]);
        }
        for (Joint j : joints.values()) {
            float[] at = j.going.now;
            j.node.floatAt(middle(at[0], JOINT), middle(at[1], JOINT)).opacity(at[2]);
        }
        if (w <= 0 || h <= 0 || cardH <= 0) {
            return;
        }
        Sketch sketch = new Sketch();
        for (Line l : lines.values()) {
            Card c = cards.get(l.card);
            if (c != null) {
                wire(sketch, l, l.joint.going.now, c.going.now);
            }
        }
        wires.picture(sketch.picture());
    }

    private static At middle(Distinction d, IntFunction<At> where) {
        float[] m = Spots.middle(d, p -> new float[] {where.apply(p).x(), where.apply(p).y()});
        return new At(m[0], m[1]);
    }

    private static At at(Place p) {
        return new At(p.x(), p.y());
    }

    /** Where a place new to the graph shown comes from: a place it is connected to that is here already, else its own spot. */
    private At origin(Board b, Place p) {
        for (Distinction d : b.graph().distinctions()) {
            if (d.places().contains(p.id())) {
                for (int q : d.places()) {
                    Card c = cards.get(Landmarks.place(b.key(), q));
                    if (c != null) {
                        return c.at();
                    }
                }
            }
        }
        return at(p);
    }

    private static Length middle(float at, float rem) {
        return new Length.Less(Length.percent(at * 100), Length.rem(rem / 2));
    }

    private void wire(Sketch sketch, Line l, float[] joint, float[] card) {
        float[] n = l.going.now;
        double unit = cardH / CARD_H;   // px in a rem
        double x0 = joint[0] * w;
        double y0 = joint[1] * h;
        double x1 = card[0] * w;
        double y1 = card[1] * h;
        double far = Math.hypot(x1 - x0, y1 - y0);
        if (far < unit) {
            return;
        }
        // A curve through a middle pushed aside by the bow; straight when there is none.
        double mx = (x0 + x1) / 2 - (y1 - y0) * n[5];
        double my = (y0 + y1) / 2 + (x1 - x0) * n[5];
        double from = Math.min(.4, JOINT / 2 * unit / far);
        double to = 1;
        while (to > from && Math.abs(curve(x0, mx, x1, to) - x1) < cardW / 2 + 2
                && Math.abs(curve(y0, my, y1, to) - y1) < cardH / 2 + 2) {
            to -= .01;
        }
        if (to <= from) {
            return;
        }
        Paint paint = fade(mix(mix(Role.EDGE, Role.DIM, Math.max(n[1], n[2])), Role.INK, n[3]), n[4], n[0]);
        double thick = unit * (.085 + .06 * n[3]);
        int parts = n[5] == 0 ? 1 : 24;
        double[] xs = new double[parts + 1];
        double[] ys = new double[parts + 1];
        for (int i = 0; i <= parts; i++) {
            double t = from + (to - from) * i / parts;
            xs[i] = curve(x0, mx, x1, t);
            ys[i] = curve(y0, my, y1, t);
        }
        sketch.polyline(xs, ys, thick, paint);
        head(sketch, xs[parts - 1], ys[parts - 1], xs[parts], ys[parts], unit * .5 * n[1], thick, paint);
        head(sketch, xs[1], ys[1], xs[0], ys[0], unit * .5 * n[2], thick, paint);
        if (l.leg != Leg.SIDE) {
            double t = from + (to - from) * .6;   // nearer what it closes to, clear of where wires cross
            sign(sketch, l.leg, curve(x0, mx, x1, t), curve(y0, my, y1, t), unit, paint, n[0]);
        }
    }

    /** An arrow's head at the second point, coming from the first; its size is how much a value goes that way. */
    private static void head(Sketch sketch, double fx, double fy, double x, double y, double size, double thick, Paint paint) {
        double far = Math.hypot(x - fx, y - fy);
        if (size < 1 || far < 1e-6) {
            return;
        }
        double ux = (x - fx) / far * size;
        double uy = (y - fy) / far * size;
        sketch.line(x, y, x - ux - uy * .6, y - uy + ux * .6, thick, paint);
        sketch.line(x, y, x - ux + uy * .6, y - uy - ux * .6, thick, paint);
    }

    /** Which closing a wire is: + or ×, drawn as two strokes on a disc that interrupts it. */
    private static void sign(Sketch sketch, Leg leg, double x, double y, double unit, Paint paint, float opacity) {
        double r = unit * .62;
        sketch.circle(x, y, r, fade(Role.PAGE, 0, opacity));
        sketch.ring(x, y, r, unit * .08, paint);
        double a = r * .5;
        double b = a * Math.sqrt(.5);
        double thick = unit * .11;
        if (leg == Leg.PLUS) {
            sketch.line(x - a, y, x + a, y, thick, paint).line(x, y - a, x, y + a, thick, paint);
        } else {
            sketch.line(x - b, y - b, x + b, y + b, thick, paint).line(x - b, y + b, x + b, y - b, thick, paint);
        }
    }

    private static double curve(double a, double b, double c, double t) {
        return (1 - t) * (1 - t) * a + 2 * (1 - t) * t * b + t * t * c;
    }

    private static Paint mix(Paint a, Paint b, float t) {
        return t <= 0 ? a : t >= 1 ? b : theme -> Color.lerp(a.in(theme), b.in(theme), t);
    }

    /** {@code p}, taken {@code clash} of the way to danger, over the page at {@code opacity}. */
    private static Paint fade(Paint p, float clash, float opacity) {
        return mix(Role.PAGE, mix(p, Role.DANGER, clash), opacity);
    }
}
