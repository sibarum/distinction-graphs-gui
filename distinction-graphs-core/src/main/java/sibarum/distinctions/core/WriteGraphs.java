package sibarum.distinctions.core;

import dev.vexelray.runtime.api.Job;
import dev.vexelray.runtime.home.Settings;
import sibarum.distinctions.core.KeepMessages.Keep;
import sibarum.distinctions.core.KeepMessages.Kept;
import sibarum.probe.Log;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;

/** Writes the person's own graphs. Each is written beside its file and moved over it, so a file is never half one. */
@Job
public final class WriteGraphs {

    private static final Log LOG = Log.of("distinction-graphs.files");

    private final Settings settings;

    public WriteGraphs(Settings settings) {
        this.settings = settings;
    }

    public Kept run(Keep k) {
        Set<String> failed = new HashSet<>();
        String problem = "";
        Path folder = ReadGraphs.folder(settings);
        for (Sheet s : k.changed()) {
            try {
                Files.createDirectories(folder);
                write(folder.resolve(s.key() + ReadGraphs.END), GraphFile.write(s));
            } catch (IOException e) {
                LOG.warn("could not save {}: {}", s.key(), e.toString());
                failed.add(s.key());
                problem = "Could not save " + s.name() + ": " + e.getMessage();
            }
        }
        for (String key : k.removed()) {
            try {
                Files.deleteIfExists(folder.resolve(key + ReadGraphs.END));
            } catch (IOException e) {
                LOG.warn("could not remove {}: {}", key, e.toString());
                problem = "Could not remove a graph's file: " + e.getMessage();
            }
        }
        if (!settings.getString(ReadGraphs.OPEN, "").equals(k.open())) {
            settings.putString(ReadGraphs.OPEN, k.open()).save();
        }
        return new Kept(failed, problem);
    }

    private static void write(Path file, String text) throws IOException {
        Path beside = file.resolveSibling(file.getFileName() + ".new");
        Files.writeString(beside, text);
        Files.move(beside, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
