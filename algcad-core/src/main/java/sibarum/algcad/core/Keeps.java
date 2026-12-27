package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import dev.vexelray.runtime.home.Settings;
import sibarum.algcad.core.DraftMessages.Keep;
import sibarum.algcad.core.DraftMessages.Kept;
import sibarum.probe.Log;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Writes the drawing, beside its file and then moved over it, so that it is never half one. */
@Job
public final class Keeps {

    private static final Log LOG = Log.of("algcad.files");

    private final Settings settings;

    public Keeps(Settings settings) {
        this.settings = settings;
    }

    public Kept run(Keep k) {
        Path file = Recalls.file(settings);
        try {
            Files.createDirectories(file.getParent());
            Path beside = file.resolveSibling("drawing.txt.new");
            Files.writeString(beside, k.lines());
            Files.move(beside, file, StandardCopyOption.REPLACE_EXISTING);
            return new Kept("");
        } catch (IOException e) {
            LOG.warn("could not write {}: {}", file, e.toString());
            return new Kept("Could not save: " + e.getMessage());
        }
    }
}
