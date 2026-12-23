package sibarum.distinctions;

import dev.vexelray.framework.shell.VexelApplication;


/**
 * Explore distinction graphs: what connects to what, and which values are given and which are computed.
 *
 * <h2>What this class is</h2>
 *
 * <p>The entry point, and the constants the rest of this package reads. That is all it is, and the reason is
 * worth knowing before anything else here: <b>the application edge is the framework's.</b> Opening an input
 * backend, installing a clipboard, remembering where the window was, attaching a clock, wiring the frame loop with
 * its wakes and its pacing, installing the dialogs, parsing the command line and closing everything in the right
 * order are all done for you.
 *
 * <p>What this application builds is in two modules. This one, {@code -gui}, is the view: {@link Recipes}, one method
 * per part, the {@link View} and its {@link Canvas}, and {@link ExplorerFlows}, what the person can do. {@code -core} is
 * the controller: the explorer, which decides, and the graph it asks. They talk by messages and nothing else.
 * {@code DistinctionGraphsAppWiring}, which builds all of it in order, is generated from them and from the
 * {@code @VexelApp} on {@code DistinctionGraphsApp} while this module compiles, so the facts below are stated once, here.
 *
 * <pre>
 * DistinctionGraphs                     the window, on the first example
 * DistinctionGraphs &lt;frames&gt;            run a fixed number of frames and quit (a script, not a session)
 * DistinctionGraphs --key=value         override a setting for this launch
 * </pre>
 *
 * <p>A misspelled flag is refused by name with the alternatives listed, rather than a stack trace before any
 * window. Needs {@code --enable-native-access=ALL-UNNAMED}.
 *
 * <p><b>{@code DistinctionGraphsApp} declares the application.</b> Its {@code starters} is everything configuring this
 * application beyond this module, listed rather than discovered: {@code Core}, which lists {@code -core}'s parts, and
 * {@code AutomationStarter}, the automation sockets, in every build, the release one included — off until the launch
 * or the title bar's plug switches them on.
 */
public final class DistinctionGraphs {

    /** The application's own name, which is what its settings directory is called. Stable across releases. */
    static final String APP = "distinction-graphs";

    /** The window's title. */
    static final String TITLE = "Distinction Graphs";

    /** Window size on a first run, in the engine's logical coordinates. */
    static final int W = 1360;
    static final int H = 860;

    /**
     * The mark, from the class path's root: {@code src/main/rc/distinction-graphs.ico}, which the pom also puts there and
     * the executable links. It starts as the framework's own; replace the file, and the window, its taskbar button
     * and the {@code .exe} all change together.
     */
    static final String ICON = "/distinction-graphs.ico";

    /**
     * The smallest this UI is still coherent at, in root ems — a floor, not the design size: one panel open, the other
     * folded, and a canvas two cards wide between them.
     *
     * <p>Named here rather than written at each use because it is read from two places that have to agree:
     * {@link Recipes#look} declares it to the framework, and a screenshot at exactly the minimum
     * ({@code ottermate --size 53emx30em shot}) is the picture that shows a panel outgrowing it.
     */
    static final float MIN_W_EM = 53;
    static final float MIN_H_EM = 30;

    /** The narrowest the window can be and have both panels open: they, and a canvas three cards wide. */
    static final float BOTH_W_EM = 66;

    /**
     * Zoom: one step out and two in. In is for type that is small on a laptop, and past two steps this UI no longer fits
     * the screen it is being read on.
     */
    static final float ZOOM_STEP = 1.25f;
    static final float ZOOM_MIN = 1 / ZOOM_STEP;
    static final float ZOOM_MAX = ZOOM_STEP * ZOOM_STEP;

    /**
     * Entry point.
     *
     * <p>There is no screenshot flag here on purpose. A picture of a running window, at a chosen size, zoom and
     * density, is {@code ottermate}'s, because it photographs the application's own device and so is correct
     * about content as well as chrome. See the README, <i>Taking a screenshot</i>.
     */
    public static void main(String[] args) {
        String[] cleaned = java.util.Arrays.stream(args).filter(s -> !s.isBlank()).toArray(String[]::new);
        VexelApplication.run(new DistinctionGraphsAppWiring(), cleaned);
    }

    private DistinctionGraphs() {
    }
}
