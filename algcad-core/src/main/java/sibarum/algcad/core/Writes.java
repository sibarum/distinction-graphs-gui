package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import sibarum.algcad.core.FileMessages.Write;
import sibarum.algcad.core.FileMessages.Written;
import sibarum.probe.Log;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** Writes a drawing in the file the person chose. */
@Job
public final class Writes {

    private static final Log LOG = Log.of("algcad.files");

    public Written run(Write w) {
        try {
            Keeps.write(Path.of(w.path()).toAbsolutePath(), w.lines() + "\n");
            return new Written(w.drawing(), w.path(), "");
        } catch (IOException | InvalidPathException e) {
            LOG.warn("could not write {}: {}", w.path(), e.toString());
            return new Written(w.drawing(), w.path(), "Could not save " + w.path());
        }
    }
}
