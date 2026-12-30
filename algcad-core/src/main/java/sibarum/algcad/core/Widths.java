package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import dev.vexelray.runtime.home.Settings;
import sibarum.algcad.core.PanelMessages.KeepWidth;
import sibarum.algcad.core.PanelMessages.KeptWidth;
import sibarum.probe.Log;

import java.io.UncheckedIOException;

/** Writes how wide a panel was made in the settings, where the window finds it as it is built. */
@Job
public final class Widths {

    private static final Log LOG = Log.of("algcad.files");
    /** Narrower than any panel can be dragged: not a width. */
    private static final float LEAST = 100;

    private final Settings settings;

    public Widths(Settings settings) {
        this.settings = settings;
    }

    /** How wide {@code panel} was made, in dp, or 0 when it never was. Reads no file: the settings are in memory by then. */
    public static float of(Settings settings, String panel) {
        float dp = settings.getFloat(key(panel), 0);
        return dp >= LEAST && dp < Float.POSITIVE_INFINITY ? dp : 0;
    }

    private static String key(String panel) {
        return panel + ".width";
    }

    public KeptWidth run(KeepWidth k) {
        if (!(k.dp() >= LEAST)) {
            return new KeptWidth("");
        }
        try {
            settings.putFloat(key(k.panel()), k.dp()).save();
            return new KeptWidth("");
        } catch (UncheckedIOException e) {
            LOG.warn("could not keep the width of {}: {}", k.panel(), e.toString());
            return new KeptWidth("Could not save: " + e.getMessage());
        }
    }
}
