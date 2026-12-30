package sibarum.algcad.march;

import dev.supirvast.vastir.core.BinaryOp;
import dev.supirvast.vastir.core.CoreModule;
import dev.supirvast.vastir.core.EntryPoint;
import dev.supirvast.vastir.core.Expr;
import dev.supirvast.vastir.core.Function;
import dev.supirvast.vastir.core.InterfaceVar;
import dev.supirvast.vastir.core.LocalVar;
import dev.supirvast.vastir.core.PushConstants;
import dev.supirvast.vastir.core.Region;
import dev.supirvast.vastir.core.ShaderStage;
import dev.supirvast.vastir.core.Statement;
import dev.supirvast.vastir.tools.Fullscreen;
import dev.supirvast.vastir.type.Type;
import dev.vexelray.ir.Ir;
import dev.vexelray.shader.ComposedShader;
import sibarum.algcad.core.Style;
import sibarum.algcad.core.lang.Program;
import sibarum.algcad.core.lang.Program.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * The shader every shape is drawn with: only the distance in it changes, and the {@link Style}. The eye, the
 * floor and the particle are the same in all of them. In its own style a ray goes all the way through and gathers light
 * near each wall, so that nothing hides what is behind it; in the others it stops at the first ({@link Surface}). Light is by
 * height, green over blue over violet, and stronger along lines of equal height. The numbers are read from the push constants,
 * so turning one makes no new shader.
 */
public final class Glow {

    /** What is pushed before the program's own numbers: aspect, yaw, pitch, how far, the middle's three, and the radius. */
    static final int EYE = 8;
    static final int PUSHED = EYE + Program.SLOTS;
    /** Which of the view's numbers is the first of where the particle is: it has the last three slots, when there is one. */
    public static final int POINT = PUSHED - 1 - 3;

    private static final int STEPS = 240;
    private static final float FOCAL = 1.9f;

    private static final PushConstants PUSH = push();

    private static PushConstants push() {
        List<PushConstants.Member> members = new ArrayList<>();
        for (int i = 0; i < PUSHED; i++) {
            members.add(new PushConstants.Member("n" + i, Ir.F32));
        }
        return new PushConstants(members);
    }

    /** The fragment stage; the vertex stage is {@link Fullscreen}'s. */
    static byte[] fragment(Shade of) {
        Function field = field(of.shape());
        InterfaceVar uv = InterfaceVar.input("vUv", Fullscreen.UV_LOCATION, Ir.V2);
        InterfaceVar color = InterfaceVar.output("fragColor", 0, Ir.V4);
        List<Statement> s = new ArrayList<>();

        Expr yaw = PUSH.read(1);
        Expr pitch = PUSH.read(2);
        Expr radius = PUSH.read(7);
        Expr middle = let(s, "middle", Ir.v3(PUSH.read(4), PUSH.read(5), PUSH.read(6)));
        Expr cy = let(s, "cy", Expr.MathCall.cos(yaw));
        Expr sy = let(s, "sy", Expr.MathCall.sin(yaw));
        Expr cp = let(s, "cp", Expr.MathCall.cos(pitch));
        Expr sp = let(s, "sp", Expr.MathCall.sin(pitch));
        Expr out = let(s, "outward", Ir.v3(Ir.mul(cp, cy), Ir.mul(cp, sy), sp));
        Expr right = let(s, "right", Ir.v3(Ir.neg(sy), cy, Ir.f(0)));
        Expr up = let(s, "up", Expr.MathCall.cross(out, right));
        Expr at = new Expr.InterfaceRead(uv);
        Expr sx = Ir.mul(Ir.sub(Ir.mul(Ir.x(at), Ir.f(2)), Ir.f(1)), PUSH.read(0));
        Expr sv = Ir.sub(Ir.f(1), Ir.mul(Ir.y(at), Ir.f(2)));
        // From the middle, so that the numbers stay small wherever the shape is.
        Expr eye = let(s, "eye", Ir.scale(out, PUSH.read(3)));
        Expr ray = let(s, "ray", Expr.MathCall.normalize(Ir.add(Ir.add(Ir.scale(right, sx), Ir.scale(up, sv)),
                Ir.scale(out, Ir.f(-FOCAL)))));

        LocalVar light = new LocalVar("light", Ir.V3);
        s.add(new Statement.DeclareVar(light, Ir.v3(0, 0, 0)));
        Expr down = floor(s, light, eye, ray, radius);

        // Only the part of the ray that is in the ball round the shape.
        Expr reach = let(s, "reach", Ir.mul(radius, Ir.f(1.3)));
        Expr b = let(s, "b", Ir.dot(eye, ray));
        Expr inside = let(s, "inside", Ir.sub(Ir.mul(b, b), Ir.sub(Ir.dot(eye, eye), Ir.mul(reach, reach))));
        Expr half = let(s, "halfway", Ir.sqrt(Ir.max(inside, Ir.f(0))));
        LocalVar t = new LocalVar("t", Ir.F32);
        LocalVar i = new LocalVar("i", Ir.I32);
        s.add(new Statement.DeclareVar(t, Ir.max(Ir.sub(Ir.neg(b), half), Ir.f(0))));
        s.add(new Statement.DeclareVar(i, Ir.i(0)));
        Expr far = let(s, "far", Ir.add(Ir.neg(b), half));

        if (of.style() == Style.GLOW) {
            gather(s, field, light, t, i, eye, ray, radius, middle, inside, far);
        } else {
            Surface.draw(s, of.style(), new Surface.Ray(field, light, t, i, eye, ray, radius, middle, inside, far, down));
        }
        // Last, so that nothing hides it.
        if (of.point()) {
            point(s, light, eye, ray, radius, middle);
        }

        Expr seen = let(s, "seen", Ir.sub(Ir.v3(1, 1, 1), Expr.MathCall.exp(Ir.neg(read(light)))));
        Expr shown = let(s, "shown", Ir.add(seen, scatter(s, at)));
        s.add(new Statement.InterfaceWrite(color, Ir.v4(Ir.x(shown), Ir.y(shown), Ir.z(shown), Ir.f(1))));
        s.add(new Statement.ReturnVoid());
        Function main = new Function("main", new Type.FunctionType(Type.VOID, List.of()), new Region(s));
        CoreModule module = new CoreModule().addFunction(field).addEntryPoint(EntryPoint.of(main, ShaderStage.FRAGMENT));
        return ComposedShader.lower(ShaderStage.FRAGMENT, module, Fullscreen.ENTRY_POINT).spirv();
    }

    /**
     * Up to half a step of the screen's 256 either way, another for each pixel and colour, and always the same there. A colour
     * between two steps is then a mixture of both, and not a ring of the nearer one, which is plain to see where a glow fades into
     * the dark. Half a step at most, so that black stays black.
     */
    private static Expr scatter(List<Statement> s, Expr at) {
        Expr[] by = new Expr[3];
        for (int i = 0; i < 3; i++) {
            Expr mixed = Ir.dot(at, Ir.v2(1271.17 + 311.7 * i, 3117.31 - 183.3 * i));
            by[i] = Ir.sub(Expr.MathCall.fract(Ir.mul(Expr.MathCall.sin(mixed), Ir.f(43758.5453))), Ir.f(.5));
        }
        return let(s, "scatter", Ir.scale(Ir.v3(by[0], by[1], by[2]), Ir.f(.998 / 255)));
    }

    /** Light from all along the ray, more of it near a wall. */
    private static void gather(List<Statement> s, Function field, LocalVar light, LocalVar t, LocalVar i, Expr eye, Expr ray,
                               Expr radius, Expr middle, Expr inside, Expr far) {
        List<Statement> step = new ArrayList<>();
        Expr p = let(step, "p", Ir.add(eye, Ir.scale(ray, read(t))));
        Expr d = let(step, "d", Ir.abs(new Expr.Call(field, List.of(Ir.add(middle, p)))));
        Expr go = let(step, "go", Ir.clamp(Ir.mul(d, Ir.f(.7)), Ir.mul(radius, Ir.f(.006)), Ir.mul(radius, Ir.f(.07))));
        Expr height = let(step, "height", Ir.div(Ir.z(p), radius));
        Expr near = let(step, "near", Ir.div(d, Ir.mul(radius, Ir.f(.009))));
        Expr wall = Expr.MathCall.exp(Ir.neg(Ir.mul(near, near)));
        Expr band = Ir.abs(Ir.sub(Expr.MathCall.fract(Ir.mul(height, Ir.f(9))), Ir.f(.5)));
        Expr line = Expr.MathCall.smoothstep(Ir.f(.40), Ir.f(.5), band);
        Expr halo = Ir.mul(Expr.MathCall.exp(Ir.neg(Ir.div(d, Ir.mul(radius, Ir.f(.07))))), Ir.f(.012));
        // To nothing at the ball's own edge, which is not to be seen.
        Expr edge = Ir.clamp(Ir.mul(Ir.sub(Ir.f(1.3), Ir.div(Ir.length(p), radius)), Ir.f(5)), Ir.f(0), Ir.f(1));
        Expr strength = let(step, "strength", Ir.mul(Ir.mul(Ir.add(Ir.mul(wall, Ir.add(Ir.f(.35), Ir.mul(line, Ir.f(1.5)))),
                halo), edge), Ir.mul(Ir.div(go, radius), Ir.f(17))));
        step.add(new Statement.Assign(light, Ir.add(read(light), Ir.scale(tint(height), strength))));
        step.add(new Statement.Assign(t, Ir.add(read(t), go)));
        step.add(new Statement.Assign(i, new Expr.Binary(BinaryOp.ADD, read(i), Ir.i(1))));
        s.add(new Statement.If(Ir.lt(Ir.f(0), inside), Region.of(new Statement.While(
                new Expr.Binary(BinaryOp.LOGICAL_AND, new Expr.Binary(BinaryOp.LESS_THAN, read(i), Ir.i(STEPS)),
                        Ir.lt(read(t), far)), new Region(step))), Region.of()));
    }

    /** Green at the top, through blue, to violet at the bottom. */
    static Expr tint(Expr height) {
        Expr top = Ir.clamp(Ir.mul(height, Ir.f(1.2)), Ir.f(0), Ir.f(1));
        Expr bottom = Ir.clamp(Ir.mul(height, Ir.f(-1.4)), Ir.f(0), Ir.f(1));
        Expr blue = Ir.v3(.0, .30, 1);
        return Ir.mix(Ir.mix(blue, Ir.v3(.02, .95, .45), Ir.v3(top, top, top)), Ir.v3(.62, .0, .95),
                Ir.v3(bottom, bottom, bottom));
    }

    /** The particle: light by how near the ray passes to it, which needs no marching, and nothing hides it. */
    private static void point(List<Statement> s, LocalVar light, Expr eye, Expr ray, Expr radius, Expr middle) {
        Expr at = Ir.v3(PUSH.read(POINT + 1), PUSH.read(POINT + 2), PUSH.read(POINT + 3));
        Expr to = let(s, "toPoint", Ir.sub(Ir.sub(at, middle), eye));
        Expr ahead = let(s, "ahead", Ir.max(Ir.dot(to, ray), Ir.f(0)));
        Expr past = let(s, "past", Ir.div(Ir.length(Ir.sub(to, Ir.scale(ray, ahead))), radius));
        Expr core = Ir.div(past, Ir.f(.026));
        Expr shine = let(s, "pointShine", Ir.add(Ir.mul(Expr.MathCall.exp(Ir.neg(Ir.mul(core, core))), Ir.f(4)),
                Ir.mul(Expr.MathCall.exp(Ir.neg(Ir.div(past, Ir.f(.05)))), Ir.f(.55))));
        s.add(new Statement.Assign(light, Ir.add(read(light), Ir.scale(Ir.v3(1, .78, .42), shine))));
    }

    /** A grid under the shape, going dark with distance. How far along the ray it is, which is below 0 when it is behind the eye. */
    private static Expr floor(List<Statement> s, LocalVar light, Expr eye, Expr ray, Expr radius) {
        Expr down = let(s, "down", Ir.div(Ir.sub(Ir.mul(radius, Ir.f(-1.05)), Ir.z(eye)), Ir.z(ray)));
        List<Statement> in = new ArrayList<>();
        Expr spot = let(in, "spot", Ir.scale(Ir.add(eye, Ir.scale(ray, down)), Ir.div(Ir.f(2), radius)));
        Expr away = let(in, "away", Ir.length(Ir.v2(Ir.x(spot), Ir.y(spot))));
        Expr width = let(in, "width", Ir.mul(Ir.div(down, radius), Ir.f(.0055)));
        Expr lines = Ir.max(gridLine(Ir.x(spot), width), gridLine(Ir.y(spot), width));
        Expr shine = let(in, "shine", Ir.mul(lines, Ir.mul(Expr.MathCall.exp(Ir.mul(away, Ir.f(-.16))), Ir.f(.55))));
        in.add(new Statement.Assign(light, Ir.scale(Ir.v3(.12, .06, .75), shine)));
        s.add(new Statement.If(Ir.lt(Ir.f(0), down), new Region(in), Region.of()));
        return down;
    }

    private static Expr gridLine(Expr v, Expr width) {
        Expr off = Ir.abs(Ir.sub(Expr.MathCall.fract(Ir.add(v, Ir.f(.5))), Ir.f(.5)));
        return Ir.sub(Ir.f(1), Expr.MathCall.smoothstep(Ir.f(0), width, off));
    }

    /** The program's distance, each node a local, so that none is worked out twice. */
    private static Function field(Program.Shape shape) {
        List<Statement> s = new ArrayList<>();
        List<Expr> made = new ArrayList<>();
        for (Node n : shape.nodes()) {
            Expr a = n.op().ordinal() < Program.Op.ADD.ordinal() ? null : made.get(n.a());
            Expr b = a == null ? null : made.get(n.b());
            made.add(switch (n.op()) {
                case CONST -> Ir.f(n.value());
                case SLOT -> PUSH.read(EYE + n.a());
                case X -> Ir.x(Ir.POINT);
                case Y -> Ir.y(Ir.POINT);
                case Z -> Ir.z(Ir.POINT);
                case ADD -> let(s, Ir.add(a, b));
                case SUB -> let(s, Ir.sub(a, b));
                case MUL -> let(s, Ir.mul(a, b));
                case DIV -> let(s, Ir.div(a, b));
                case NEG -> let(s, Ir.neg(a));
                case SQRT -> let(s, Ir.sqrt(a));
                case ABS -> let(s, Ir.abs(a));
                case SIGN -> let(s, Expr.MathCall.sign(a));
                case MIN -> let(s, Ir.min(a, b));
                case MAX -> let(s, Ir.max(a, b));
                case SIN -> let(s, Expr.MathCall.sin(a));
                case COS -> let(s, Expr.MathCall.cos(a));
                case EXP -> let(s, Expr.MathCall.exp(a));
            });
        }
        s.add(new Statement.Return(made.get(shape.root())));
        return new Function("field", new Type.FunctionType(Ir.F32, List.of(Ir.V3)), new Region(s));
    }

    private static Expr let(List<Statement> s, Expr value) {
        return let(s, "v" + s.size(), value);
    }

    static Expr let(List<Statement> s, String name, Expr value) {
        LocalVar v = new LocalVar(name, value.type());
        s.add(new Statement.DeclareVar(v, value));
        return read(v);
    }

    static Expr read(LocalVar v) {
        return new Expr.Read(v);
    }

    private Glow() {
    }
}
