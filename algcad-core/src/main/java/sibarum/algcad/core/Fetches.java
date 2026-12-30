package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import sibarum.algcad.core.FileMessages.Fetch;
import sibarum.algcad.core.FileMessages.Fetched;
import sibarum.probe.Log;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** Reads a file the person chose. */
@Job
public final class Fetches {

    private static final Log LOG = Log.of("algcad.files");
    /** Every line gets a field of its own, so something this long was not written as a drawing. */
    private static final long MOST = 256 * 1024;

    public Fetched run(Fetch f) {
        try {
            Path file = Path.of(f.path());
            if (Files.size(file) > MOST) {
                return new Fetched(f.path(), "", "Could not open " + file.getFileName() + ": it is too long to be a drawing.");
            }
            String text = Files.readString(file).replace("\r\n", "\n");
            text = text.startsWith("\uFEFF") ? text.substring(1) : text;
            // The end of the last line, and not another line.
            return new Fetched(f.path(), text.endsWith("\n") ? text.substring(0, text.length() - 1) : text, "");
        } catch (CharacterCodingException e) {
            return new Fetched(f.path(), "", "Could not open " + Path.of(f.path()).getFileName() + ": it is not text.");
        } catch (IOException | InvalidPathException e) {
            LOG.warn("could not read {}: {}", f.path(), e.toString());
            return new Fetched(f.path(), "", "Could not open " + f.path());
        }
    }
}
