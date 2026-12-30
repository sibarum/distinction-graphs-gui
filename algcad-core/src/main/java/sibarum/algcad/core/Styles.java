package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import dev.vexelray.runtime.home.Settings;
import sibarum.algcad.core.DisplayMessages.KeepStyle;
import sibarum.algcad.core.DisplayMessages.KeptStyle;
import sibarum.probe.Log;

import java.io.UncheckedIOException;
import java.util.Arrays;

/** Writes which style was chosen in the settings, where the window finds it as it is built. It is of every drawing, and of none. */
@Job
public final class Styles {

    private static final Log LOG = Log.of("algcad.files");
    private static final String KEY = "display.style";

    private final Settings settings;

    public Styles(Settings settings) {
        this.settings = settings;
    }

    /** The one last chosen, or {@link Style#GLOW}. Reads no file: the settings are in memory by then. */
    public static Style of(Settings settings) {
        String name = settings.getString(KEY, "");
        return Arrays.stream(Style.values()).filter(s -> s.name().equals(name)).findFirst().orElse(Style.GLOW);
    }

    public KeptStyle run(KeepStyle k) {
        try {
            settings.putString(KEY, k.style().name()).save();
            return new KeptStyle("");
        } catch (UncheckedIOException e) {
            LOG.warn("could not keep the style {}: {}", k.style(), e.toString());
            return new KeptStyle("Could not save: " + e.getMessage());
        }
    }
}
