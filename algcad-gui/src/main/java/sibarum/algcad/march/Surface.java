package sibarum.algcad.march;

import dev.supirvast.vastir.core.BinaryOp;
import dev.supirvast.vastir.core.Expr;
import dev.supirvast.vastir.core.Function;
import dev.supirvast.vastir.core.LocalVar;
import dev.supirvast.vastir.core.Region;
import dev.supirvast.vastir.core.Statement;
import dev.vexelray.ir.Ir;
import sibarum.algcad.core.Style;

import java.util.ArrayList;
import java.util.List;

import static sibarum.algcad.march.Glow.let;
import static sibarum.algcad.march.Glow.read;

/** The styles that show the first wall a ray comes to, and hide what is behind it. They differ in the colour of the wall alone. */
final class Surface {

    /**
     * A ray, as {@link Glow} has it.
     *
     * @param light  what is seen so far, which is the floor's
     * @param t      how far along it is, which is where it enters the ball round the shape
     * @param i      how many steps it took
     * @param inside above 0 when it goes through that ball, and {@code far} where it leaves it
     * @param down   where the floor is
     */
    record Ray(Function field, LocalVar light, LocalVar t, LocalVar i, Expr eye, Expr ray, Expr radius, Expr middle,
               Expr inside, Expr far, Expr down) {

        Expr at(Expr along) {
            return Ir.add(eye, Ir.scale(ray, along));
        }

        /** The distance at a point counted from the middle. */
        Expr distance(Expr p) {
            return new Expr.Call(field, List.of(Ir.add(middle, p)));
        }

        /** This part of the shape's radius. */
        Expr part(double of) {
            return Ir.mul(radius, Ir.f(of));
        }
    }

    private static final int STEPS = 400;
    private static final int IDLE = 40;
    private static final int HALVINGS = 8;
    private static final int SHADOW = 80;
    private static final int THIRDS = 9;
    /** What a line is wide, for each unit of distance from the eye: about a pixel and a half in a window of the usual size. */
    private static final double LINE = .0022;

    /**
     * What the march found, beside how far it went.
     *
     * @param hit  1 when there is a wall
     * @param edge how surely it passed a silhouette on the way, and {@code at} how far along that was
     * @param sign 1 when it came from outside, -1 when the eye is within the shape
     * @param cap  1 when the wall is only where the ball cuts the shape off
     */
    private record Found(LocalVar hit, LocalVar edge, LocalVar at, Expr sign, LocalVar cap) {
    }

    static void draw(List<Statement> s, Style style, Ray r) {
        LocalVar hit = flag(s, "hit");
        LocalVar edge = flag(s, "edge");
        LocalVar at = flag(s, "edgeAt");
        LocalVar cap = flag(s, "cap");
        List<Statement> through = new ArrayList<>();
        Expr first = let(through, "first", r.distance(let(through, "entry", r.at(read(r.t())))));
        Expr sign = let(through, "side", Ir.sub(Ir.mul(Ir.step(Ir.f(0), first), Ir.f(2)), Ir.f(1)));
        // One that goes on past the ball is cut off there, and the cut is a wall.
        through.add(new Statement.If(and(Ir.lt(first, Ir.f(0)), Ir.lt(Ir.f(0), read(r.t()))),
                Region.of(new Statement.Assign(cap, Ir.f(1)), new Statement.Assign(hit, Ir.f(1))), Region.of()));
        Found found = new Found(hit, edge, at, sign, cap);
        march(through, r, found, style == Style.OUTLINE);
        List<Statement> wall = new ArrayList<>();
        // The floor is seen where it is nearer.
        Expr nearer = Ir.mul(Ir.step(Ir.f(0), r.down()), Ir.step(r.down(), read(r.t())));
        wall.add(new Statement.Assign(r.light(), Ir.scale(read(r.light()), nearer)));
        Expr p = let(wall, "p", r.at(read(r.t())));
        Expr n = normal(wall, r, found, "n", p);
        Expr colour = let(wall, "colour", colour(wall, style, r, found, p, n));
        wall.add(new Statement.Assign(r.light(), Ir.add(read(r.light()), toLight(colour))));
        through.add(new Statement.If(Ir.lt(Ir.f(.5), read(hit)), new Region(wall), Region.of()));
        if (style == Style.OUTLINE) {
            through.add(new Statement.Assign(r.light(), Ir.add(read(r.light()),
                    Ir.scale(Glow.tint(Ir.div(Ir.z(r.at(read(at))), r.radius())), Ir.mul(read(edge), Ir.f(1.6))))));
        }
        if (style == Style.STEPS) {
            // Of every ray, and not only of those that hit: one that only passes near a wall works hardest.
            // The few that empty space takes are not counted, or the ball round the shape would be seen.
            Expr worked = let(through, "worked", Ir.div(Ir.max(Ir.sub(new Expr.Convert(read(r.i()), Ir.F32), Ir.f(IDLE)), Ir.f(0)),
                    Ir.f(65)));
            through.add(new Statement.Assign(r.light(), Ir.add(read(r.light()), Ir.add(Ir.scale(Ir.v3(.55, .02, 1.1), worked),
                    Ir.scale(Ir.v3(1.6, .10, .9), Ir.mul(worked, Ir.mul(worked, worked)))))));
        }
        s.add(new Statement.If(Ir.lt(Ir.f(0), r.inside()), new Region(through), Region.of()));
    }

    /**
     * As far as the space around it is empty, again and again, until there is none or the other side of a wall is reached. That is
     * then halved back to, so that a step too long, where the distance is not exact, moves no wall.
     */
    private static void march(List<Statement> s, Ray r, Found f, boolean edges) {
        LocalVar before = new LocalVar("before", Ir.F32);
        LocalVar last = new LocalVar("last", Ir.F32);
        s.add(new Statement.DeclareVar(before, read(r.t())));
        s.add(new Statement.DeclareVar(last, Ir.f(1e6)));
        List<Statement> step = new ArrayList<>();
        Expr d = let(step, "d", Ir.mul(r.distance(r.at(read(r.t()))), f.sign()));
        if (edges) {
            // It came near a wall and is going away again: a silhouette is there, more surely the nearer it was.
            Expr sure = let(step, "sure", Ir.sub(Ir.f(1), Expr.MathCall.smoothstep(Ir.f(.6), Ir.f(1.4),
                    Ir.div(read(last), Ir.mul(read(r.t()), Ir.f(LINE))))));
            step.add(new Statement.If(and(Ir.lt(read(last), d), Ir.lt(read(f.edge()), sure)),
                    Region.of(new Statement.Assign(f.edge(), sure), new Statement.Assign(f.at(), read(r.t()))), Region.of()));
            step.add(new Statement.Assign(last, d));
        }
        step.add(new Statement.If(Ir.lt(d, r.part(.0006)), Region.of(new Statement.Assign(f.hit(), Ir.f(1))),
                Region.of(new Statement.Assign(before, read(r.t())), new Statement.Assign(r.t(), Ir.add(read(r.t()),
                        Ir.clamp(Ir.mul(d, Ir.f(.6)), r.part(.0012), r.part(.07)))))));
        step.add(next(r.i()));
        s.add(new Statement.While(and(new Expr.Binary(BinaryOp.LESS_THAN, read(r.i()), Ir.i(STEPS)),
                and(Ir.lt(read(r.t()), r.far()), Ir.lt(read(f.hit()), Ir.f(.5)))), new Region(step)));

        LocalVar j = new LocalVar("j", Ir.I32);
        List<Statement> halve = new ArrayList<>();
        Expr mid = let(halve, "mid", Ir.mul(Ir.add(read(before), read(r.t())), Ir.f(.5)));
        halve.add(new Statement.If(Ir.lt(Ir.mul(r.distance(r.at(mid)), f.sign()), r.part(.0003)),
                Region.of(new Statement.Assign(r.t(), mid)), Region.of(new Statement.Assign(before, mid))));
        halve.add(next(j));
        s.add(new Statement.If(and(Ir.lt(Ir.f(.5), read(f.hit())), Ir.lt(read(f.cap()), Ir.f(.5))),
                Region.of(new Statement.DeclareVar(j, Ir.i(0)),
                        new Statement.While(new Expr.Binary(BinaryOp.LESS_THAN, read(j), Ir.i(HALVINGS)), new Region(halve))),
                Region.of()));
    }

    /** Which way the wall faces at {@code p}, always toward the side the ray came from. On a cut, that is outward. */
    private static Expr normal(List<Statement> s, Ray r, Found f, String name, Expr p) {
        Expr e = r.part(.0015);
        Expr[] slope = new Expr[3];
        for (int axis = 0; axis < 3; axis++) {
            Expr by = Ir.v3(axis == 0 ? e : Ir.f(0), axis == 1 ? e : Ir.f(0), axis == 2 ? e : Ir.f(0));
            slope[axis] = Ir.sub(r.distance(Ir.add(p, by)), r.distance(Ir.sub(p, by)));
        }
        Expr sloped = let(s, name + "Slope", Ir.scale(Ir.v3(slope[0], slope[1], slope[2]), f.sign()));
        // Nowhere steeper, as at the very point of a cone, it faces the eye.
        Expr some = let(s, name + "Some", Ir.step(Ir.mul(e, Ir.f(1e-3)), Ir.length(sloped)));
        Expr either = Ir.mix(Ir.neg(r.ray()), sloped, Ir.broadcast(some, Ir.V3));
        return let(s, name, Expr.MathCall.normalize(Ir.mix(either, p, Ir.broadcast(read(f.cap()), Ir.V3))));
    }

    private static Expr colour(List<Statement> s, Style style, Ray r, Found f, Expr p, Expr n) {
        Expr height = let(s, "height", Ir.div(Ir.z(p), r.radius()));
        Expr facing = let(s, "facing", Ir.clamp(Ir.neg(Ir.dot(n, r.ray())), Ir.f(0), Ir.f(1)));
        return switch (style) {
            case GLOW, STEPS -> Ir.v3(0, 0, 0);   // drawn by others
            case SOLID -> solid(s, r, f, p, n, height, facing);
            case CONTOURS -> contours(s, r, n, height, facing);
            case OUTLINE -> outline(s, r, f, p, n, height, facing);
            case SLOPES -> slopes(s, n);
            case DEPTH -> depth(s, r);
        };
    }

    /** One light over the shoulder, with the shadows it casts, a little from everywhere, and a shine. */
    private static Expr solid(List<Statement> s, Ray r, Found f, Expr p, Expr n, Expr height, Expr facing) {
        Expr sun = Ir.v3(.6583, -.1097, .7447);
        Expr lit = let(s, "lit", Ir.max(Ir.dot(n, sun), Ir.f(0)));
        LocalVar clear = new LocalVar("clear", Ir.F32);
        LocalVar far = new LocalVar("sunward", Ir.F32);
        LocalVar low = new LocalVar("low", Ir.F32);
        LocalVar high = new LocalVar("high", Ir.F32);
        LocalVar went = new LocalVar("went", Ir.F32);
        LocalVar k = new LocalVar("k", Ir.I32);
        s.add(new Statement.DeclareVar(clear, Ir.f(1)));
        s.add(new Statement.DeclareVar(far, r.part(.02)));
        s.add(new Statement.DeclareVar(low, read(far)));
        s.add(new Statement.DeclareVar(high, read(far)));
        s.add(new Statement.DeclareVar(went, Ir.f(0)));
        s.add(new Statement.DeclareVar(k, Ir.i(0)));
        Expr from = let(s, "from", Ir.add(p, Ir.scale(n, r.part(.006))));
        List<Statement> step = new ArrayList<>();
        Expr d = let(step, "gap", Ir.mul(r.distance(Ir.add(from, Ir.scale(sun, read(far)))), f.sign()));
        Expr seen = let(step, "open", Ir.div(d, read(far)));
        Expr next = let(step, "next", Ir.clamp(Ir.mul(Ir.abs(d), Ir.f(.7)), r.part(.008), r.part(.06)));
        step.add(new Statement.If(Ir.lt(seen, read(clear)), Region.of(new Statement.Assign(clear, seen),
                new Statement.Assign(low, Ir.sub(read(far), read(went))), new Statement.Assign(high, Ir.add(read(far), next))), Region.of()));
        step.add(new Statement.Assign(went, next));
        step.add(new Statement.Assign(far, Ir.add(read(far), next)));
        step.add(next(k));
        // Of the points alone the nearest is now one and now another, and a shadow's edge has ripples: so it is looked for between
        // those beside it, a third of the way less each time.
        List<Statement> third = new ArrayList<>();
        Expr part = let(third, "third", Ir.div(Ir.sub(read(high), read(low)), Ir.f(3)));
        Expr one = let(third, "one", Ir.add(read(low), part));
        Expr two = let(third, "two", Ir.sub(read(high), part));
        Expr atOne = let(third, "atOne", Ir.div(Ir.mul(r.distance(Ir.add(from, Ir.scale(sun, one))), f.sign()), one));
        Expr atTwo = let(third, "atTwo", Ir.div(Ir.mul(r.distance(Ir.add(from, Ir.scale(sun, two))), f.sign()), two));
        third.add(new Statement.Assign(clear, Ir.min(read(clear), Ir.min(atOne, atTwo))));
        third.add(new Statement.If(Ir.lt(atOne, atTwo), Region.of(new Statement.Assign(high, two)), Region.of(new Statement.Assign(low, one))));
        third.add(next(k));
        // None on a cut, which has the shape itself on its far side.
        s.add(new Statement.If(and(Ir.lt(Ir.f(0), lit), Ir.lt(read(f.cap()), Ir.f(.5))), Region.of(new Statement.While(and(
                new Expr.Binary(BinaryOp.LESS_THAN, read(k), Ir.i(SHADOW)), and(Ir.lt(read(far), r.part(2.4)),
                        Ir.lt(Ir.f(0), read(clear)))), new Region(step)), new Statement.Assign(k, Ir.i(0)),
                new Statement.While(and(new Expr.Binary(BinaryOp.LESS_THAN, read(k), Ir.i(THIRDS)), Ir.lt(Ir.f(0), read(clear))),
                        new Region(third))), Region.of()));
        Expr direct = let(s, "direct", Ir.mul(lit, Expr.MathCall.smoothstep(Ir.f(0), Ir.f(.1), read(clear))));
        Expr half = Expr.MathCall.normalize(Ir.sub(sun, r.ray()));
        Expr shine = Expr.MathCall.pow(Ir.max(Ir.dot(n, half), Ir.f(1e-4)), Ir.f(48));
        Expr around = Ir.add(Ir.f(.08), Ir.mul(facing, Ir.f(.24)));
        return Ir.add(Ir.scale(let(s, "paint", Ir.mix(Glow.tint(height), Ir.v3(.35, .35, .35), Ir.v3(.12, .12, .12))),
                Ir.add(around, Ir.mul(direct, Ir.f(.85)))), Ir.scale(Ir.v3(1, 1, 1), Ir.mul(Ir.mul(shine, direct), Ir.f(.35))));
    }

    /** A line at every 9/200 of the radius up, as wide however the wall leans. */
    private static Expr contours(List<Statement> s, Ray r, Expr n, Expr height, Expr facing) {
        Expr gap = Ir.f(.045);
        Expr off = Ir.mul(Ir.sub(Ir.f(.5), Ir.abs(Ir.sub(Expr.MathCall.fract(Ir.div(height, gap)), Ir.f(.5)))), gap);
        Expr lean = Ir.sqrt(Ir.max(Ir.sub(Ir.f(1), Ir.mul(Ir.z(n), Ir.z(n))), Ir.f(.01)));
        Expr away = let(s, "away", Ir.div(Ir.mul(off, r.radius()), Ir.mul(lean, Ir.mul(read(r.t()), Ir.f(LINE)))));
        Expr line = Ir.sub(Ir.f(1), Expr.MathCall.smoothstep(Ir.f(.4), Ir.f(1.2), away));
        return Ir.scale(Glow.tint(height), Ir.add(Ir.mul(line, Ir.add(Ir.f(.35), Ir.mul(facing, Ir.f(.6)))), Ir.f(.012)));
    }

    /** A line where the wall bends in less than a line's width. The silhouettes are the march's, and added to these. */
    private static Expr outline(List<Statement> s, Ray r, Found f, Expr p, Expr n, Expr height, Expr facing) {
        Expr w = let(s, "wide", Ir.mul(read(r.t()), Ir.f(LINE * .8)));
        Expr side = let(s, "across", Expr.MathCall.normalize(Expr.MathCall.cross(n, Ir.add(r.ray(), Ir.v3(.013, .017, .011)))));
        Expr along = let(s, "along", Expr.MathCall.cross(n, side));
        Expr bend = Ir.f(0);
        for (int k = 0; k < 2; k++) {
            Expr by = Ir.scale(k == 0 ? side : along, w);
            Expr one = normal(s, r, f, "one" + k, Ir.add(p, by));
            Expr other = normal(s, r, f, "other" + k, Ir.sub(p, by));
            bend = Ir.max(bend, Ir.sub(Ir.f(1), Ir.dot(one, other)));
        }
        Expr crease = Ir.mul(Expr.MathCall.smoothstep(Ir.f(.06), Ir.f(.25), let(s, "bend", bend)), Ir.sub(Ir.f(1), read(f.cap())));
        return Ir.scale(Glow.tint(height), Ir.add(Ir.mul(crease, Ir.f(.8)), Ir.mul(facing, Ir.f(.018))));
    }

    /** A colour for each way to face: more green the more it faces up. */
    private static Expr slopes(List<Statement> s, Expr n) {
        Expr part = let(s, "turned", Ir.scale(Ir.add(Ir.v3(Ir.x(n), Ir.z(n), Ir.neg(Ir.y(n))), Ir.v3(1, 1, 1)), Ir.f(.5)));
        return Ir.mul(Ir.mul(part, part), part);
    }

    /** From green, where the ball round the shape begins, through blue to a dark red at its other end. */
    private static Expr depth(List<Statement> s, Ray r) {
        Expr begins = Ir.sub(Ir.length(r.eye()), r.radius());
        Expr past = let(s, "deep", Ir.clamp(Ir.div(Ir.sub(read(r.t()), begins), r.part(2)), Ir.f(0), Ir.f(1)));
        Expr near = Ir.clamp(Ir.mul(past, Ir.f(2.5)), Ir.f(0), Ir.f(1));
        Expr deep = Ir.clamp(Ir.mul(Ir.sub(past, Ir.f(.4)), Ir.f(2.2)), Ir.f(0), Ir.f(1));
        Expr blue = Ir.v3(.0, .16, .85);
        return Ir.mix(Ir.mix(Ir.v3(.02, .95, .45), blue, Ir.v3(near, near, near)), Ir.v3(.16, .0, .06), Ir.v3(deep, deep, deep));
    }

    /** The light that is seen as this colour, since what is seen of light is less the more there is. */
    private static Expr toLight(Expr colour) {
        return Ir.neg(Expr.MathCall.log(Ir.sub(Ir.v3(1, 1, 1), Expr.MathCall.min(colour, Ir.v3(.98, .98, .98)))));
    }

    private static LocalVar flag(List<Statement> s, String name) {
        LocalVar v = new LocalVar(name, Ir.F32);
        s.add(new Statement.DeclareVar(v, Ir.f(0)));
        return v;
    }

    private static Statement next(LocalVar i) {
        return new Statement.Assign(i, new Expr.Binary(BinaryOp.ADD, read(i), Ir.i(1)));
    }

    private static Expr and(Expr a, Expr b) {
        return new Expr.Binary(BinaryOp.LOGICAL_AND, a, b);
    }

    private Surface() {
    }
}
