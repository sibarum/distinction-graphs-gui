package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import dev.vexelray.runtime.home.Settings;
import sibarum.algcad.core.DraftMessages.Recall;
import sibarum.algcad.core.DraftMessages.Recalled;
import sibarum.probe.Log;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads the drawing: its lines, as they are, in {@code drawing.txt} in the application's home folder. */
@Job
public final class Recalls {

    private static final Log LOG = Log.of("algcad.files");

    private final Settings settings;

    public Recalls(Settings settings) {
        this.settings = settings;
    }

    static Path file(Settings settings) {
        return settings.path().toAbsolutePath().resolveSibling("drawing.txt");
    }

    public Recalled run(Recall r) {
        Path file = file(settings);
        try {
            return new Recalled(Files.exists(file) ? Files.readString(file) : null, "");
        } catch (IOException e) {
            LOG.warn("could not read {}: {}", file, e.toString());
            return new Recalled(null, "Could not read " + file + ". Nothing is kept until it can be.");
        }
    }
}
