package sibarum.algcad;

import dev.vexelray.framework.shell.VexelApplication;

/**
 * Write equations, get shapes. The entry point, and the facts the rest of this package reads; {@code AlgCadAppWiring},
 * which builds everything in order, is generated from {@link Recipes} and {@link AlgCadApp}.
 */
public final class AlgCad {

    /** What the settings folder is called. Stable across releases. */
    static final String APP = "algcad";
    static final String TITLE = "algCAD";
    static final int W = 1440;
    static final int H = 900;
    static final String ICON = "/algcad.ico";

    /** The smallest window this is still coherent in, in rem: both panels, and a picture as wide as one. */
    static final float MIN_W_EM = 74;
    static final float MIN_H_EM = 34;

    static final float ZOOM_STEP = 1.25f;
    static final float ZOOM_MIN = 1 / ZOOM_STEP;
    static final float ZOOM_MAX = ZOOM_STEP * ZOOM_STEP;

    public static void main(String[] args) {
        String[] cleaned = java.util.Arrays.stream(args).filter(s -> !s.isBlank()).toArray(String[]::new);
        VexelApplication.run(new AlgCadAppWiring(), cleaned);
    }

    private AlgCad() {
    }
}
