package sibarum.distinctions;

import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.NodeEvent;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Paint;
import dev.vexelray.gui.draw.Sketch;
import sibarum.distinctions.core.Strokes;

import java.util.Random;

/**
 * What the graph worked out, on a tube: a beam writes the value once, stroke after stroke, and it stays lit. What was
 * there before dies away under it. On the light page it is a pen on paper, and nothing glows.
 *
 * <p>A value that is one of two shakes loose and snaps to the other, as it does when the pair is exchanged. That snap is
 * the one thing here that changes in a single frame, on purpose. It may happen on hover for {@code Unclip}'s reasons: it adds
 * nothing, both values being the card's already, and it changes nothing the pointer can hit.
 *
 * <p>It moves only when {@link #at} says how long it has been, or {@link #shake} how far, which are the canvas's motions.
 */
final class Tube {

    /** How tall the tube is, and a digit on it, in rem. */
    static final float TALL = 1.7f;
    private static final float DIGIT = .95f;
    /** How thick a stroke is, in rem. */
    private static final float THICK = .11f;
    /** The narrowest a long value is drawn, as a part of its size. Past it, type reads better. */
    private static final float LEAST = .7f;

    /** How long the beam takes over a value, however long that is, and how long an old one takes to go, in ms. */
    private static final double BEAM = 250;
    private static final double DECAY = 180;
    /** How long the beam waits for each round the reading took to get here, and the longest it ever does. */
    private static final double ROUND = 80;
    private static final double LONGEST = 480;

    /** How long shaking loose takes, the snap and settling after it included, in ms, and how far through the snap is. */
    static final long SHAKE = 180;
    private static final double SNAP = .66;
    /** How far a stroke shakes at most, as a part of a digit's height, and how many flecks of static there are then. */
    private static final double LOOSE = .13;
    private static final int FLECKS = 7;

    final Node node;
    private String text = "";
    private Strokes strokes;
    private Paint tone;
    /** How much of the value is written, now and as the last {@link #say} found it. */
    private double written = 1;
    private double from = 1;
    private double wait;
    /** What was here before, and how lit it still is. */
    private Strokes old;
    private Paint oldTone;
    private float glow;
    private float glowFrom;
    /** The other value, while it is what is shown, or being shaken away from. */
    private String otherText;
    private Strokes other;
    /** What it is shaking loose from, how far through that is, and whether {@link #at} is what drives it. */
    private String looseText = "";
    private Strokes loose;
    private double shook = 1;
    private double shookFrom = 1;
    private boolean said;
    private final Random fuzz = new Random();   // each tube has noise of its own
    private float w;
    private float h;

    Tube(Gui gui) {
        node = gui.box().floatAt(Length.ZERO, Length.ZERO).size(Length.percent(100), Length.percent(100)).hitInert(true);
        gui.hear(node, NodeEvent.RESIZE, layout -> {
            w = layout.rect().w();
            h = layout.rect().h();
            draw();
        });
    }

    /** Whether {@code text} can be read on a tube {@code rem} wide. */
    static boolean fits(String text, float rem) {
        return Strokes.of(text).filter(s -> s.width() * DIGIT * LEAST <= rem).isPresent();
    }

    /** From here on, {@link #at} counts from now, and goes on with what is not finished. */
    void hold() {
        from = written;
        glowFrom = glow;
        shookFrom = shook;
        said |= shook < 1;   // whatever began it, at() finishes it
        wait = 0;
    }

    /** What can be read on it now. */
    String reads() {
        return shook < SNAP ? looseText : other != null ? otherText : text;
    }

    private Strokes face() {
        return shook < SNAP ? loose : other != null ? other : strokes;
    }

    /**
     * Be about to show {@code value} instead of its own, or its own when that is null, and say whether that is a change.
     * {@link #shake} then does it.
     */
    boolean turn(String value) {
        Strokes to = value == null ? null : Strokes.of(value).orElse(null);
        if (strokes == null || to == null && other == null && shook >= 1 || to != null && other != null && value.equals(otherText)) {
            return false;
        }
        loosen();
        other = to;
        otherText = value;
        said = false;
        return true;
    }

    /** Begin to shake loose from what is on it now. */
    private void loosen() {
        looseText = reads();
        loose = face();
        shook = 0;
    }

    /** It is {@code part} of the way through shaking loose. */
    void shake(double part) {
        shook = part;
        draw();
    }

    /** How much of its value is written, 1 when all of it is. */
    double written() {
        return written;
    }

    /** Write {@code text}, or nothing when it is empty, once the reading's {@code round} comes. */
    void say(String text, Paint tone, int round) {
        Strokes next = text.isEmpty() ? null : Strokes.of(text).orElse(null);
        if (next != null && strokes != null && tone == this.tone && tone == Look.AMBER && written >= 1) {
            // Still one of two: it goes from one to the other the way it does when it is glimpsed.
            if (!text.equals(reads())) {
                loosen();
            }
            this.text = text;
            strokes = next;
            other = null;
        } else if (!text.equals(this.text) || tone != this.tone && !text.isEmpty()) {
            if (strokes != null && written > 0) {
                old = face();
                other = null;
                shook = 1;
                oldTone = this.tone;
                glow = 1;
            }
            this.text = text;
            this.tone = tone;
            strokes = next;
            written = strokes == null ? 1 : 0;
        }
        hold();
        wait = Math.min(LONGEST, round * ROUND);
    }

    /** When there is nothing left to move, in ms from the last {@link #say}. */
    double ends() {
        return Math.max(from < 1 ? wait + BEAM : 0, Math.max(glowFrom > 0 ? DECAY : 0, said && shookFrom < 1 ? SHAKE : 0));
    }

    /** It is {@code ms} since the last {@link #say}. */
    void at(double ms) {
        double was = written;
        float lit = glow;
        written = from + (1 - from) * Math.max(0, Math.min(1, (ms - wait) / BEAM));
        glow = glowFrom * (float) Math.max(0, 1 - ms / DECAY);
        if (glow == 0) {
            old = null;
        }
        boolean shaking = said && shook < 1;
        if (shaking) {
            shook = Math.min(1, shookFrom + ms / SHAKE);
        }
        if (written != was || glow != lit || shaking) {
            draw();
        }
    }

    private void draw() {
        if (w <= 0 || h <= 0) {
            return;
        }
        Sketch sketch = new Sketch();
        if (old != null) {
            write(sketch, old, Look.lit(oldTone, glow), Look.halo(oldTone, glow), 1, 0);
        }
        Strokes face = face();
        if (face != null && written > 0) {
            // Further and further until it snaps, and then quickly still.
            double far = shook >= 1 ? 0 : shook < SNAP ? shook / SNAP : (1 - shook) / (1 - SNAP) * .5;
            write(sketch, face, tone, Look.halo(tone, 1), written, far);
            double rem = h / TALL;
            for (int i = 0; i < FLECKS * far; i++) {
                double x = fuzz.nextDouble() * w * .9;
                double y = fuzz.nextDouble() * h;
                sketch.line(x, y, x + rem * (.1 + .5 * fuzz.nextDouble()), y, rem * .05, Look.lit(tone, .45f));
            }
        }
        node.picture(sketch.picture());
    }

    private void write(Sketch sketch, Strokes s, Paint ink, Paint halo, double part, double far) {
        double rem = h / TALL;
        double thick = rem * THICK;
        double tall = Math.min(rem * DIGIT, (w - 2 * thick) / Math.max(.01, s.width()));
        double top = (h - tall) / 2 + tall * .1;
        double[] off = new double[s.lines().size() * 2];
        for (int i = 0; far > 0 && i < off.length; i++) {
            off[i] = (fuzz.nextDouble() * 2 - 1) * far * LOOSE * tall;
        }
        // The light round the strokes first, so that it is under all of them.
        trace(sketch, s, halo, thick * 3.4, tall, thick, top, part, off);
        double[] beam = trace(sketch, s, ink, thick, tall, thick, top, part, off);
        if (part < 1) {
            sketch.circle(beam[0], beam[1], thick * 2.2, halo).circle(beam[0], beam[1], thick * 1.1, Look.BEAM);
        }
    }

    /** Draw the first {@code part} of {@code s}, each stroke {@code off} by its own x and y, and say where that ends. */
    private static double[] trace(Sketch sketch, Strokes s, Paint paint, double thick, double tall, double left, double top,
                                  double part, double[] off) {
        double more = s.length() * part;
        int n = 0;
        double[] at = new double[2];
        for (float[] line : s.lines()) {
            double dx = off[n++];
            double dy = off[n++];
            for (int i = 2; i < line.length; i += 2) {
                double far = Math.hypot(line[i] - line[i - 2], line[i + 1] - line[i - 1]);
                double go = part >= 1 ? 1 : Math.min(1, more / Math.max(1e-9, far));
                double x = left + dx + line[i - 2] * tall;
                double y = top + dy + line[i - 1] * tall;
                at[0] = x + (line[i] - line[i - 2]) * tall * go;
                at[1] = y + (line[i + 1] - line[i - 1]) * tall * go;
                sketch.line(x, y, at[0], at[1], thick, paint);
                more -= far;
                if (part < 1 && more <= 0) {
                    return at;
                }
            }
        }
        return at;
    }
}
