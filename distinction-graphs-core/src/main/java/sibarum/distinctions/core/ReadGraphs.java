package sibarum.distinctions.core;

import dev.vexelray.runtime.api.Job;
import dev.vexelray.runtime.home.Settings;
import sibarum.distinctions.core.KeepMessages.Recall;
import sibarum.distinctions.core.KeepMessages.Recalled;
import sibarum.probe.Log;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads the person's own graphs: a file each, in {@code graphs} in the application's home folder. One that cannot be
 * read is left alone and said to be.
 */
@Job
public final class ReadGraphs {

    static final String OPEN = "graph.open";
    static final String END = ".graph.txt";

    private static final Log LOG = Log.of("distinction-graphs.files");
    private static final Pattern NAMED = Pattern.compile(Sheet.MINE + "(\\d{1,8})" + Pattern.quote(END));

    private final Settings settings;

    public ReadGraphs(Settings settings) {
        this.settings = settings;
    }

    static Path folder(Settings settings) {
        return settings.path().toAbsolutePath().resolveSibling("graphs");
    }

    public Recalled run(Recall r) {
        List<Sheet> sheets = new ArrayList<>();
        List<String> unread = new ArrayList<>();
        int last = 0;
        Path folder = folder(settings);
        if (Files.isDirectory(folder)) {
            try (Stream<Path> files = Files.list(folder)) {
                for (Path file : files.sorted(Comparator.comparingInt(ReadGraphs::number)).toList()) {
                    int number = number(file);
                    if (number < 0) {
                        continue;   // not one of these, so nobody's business here
                    }
                    last = Math.max(last, number);
                    try {
                        sheets.add(GraphFile.read(Sheet.MINE + number, Files.readString(file)));
                    } catch (IOException | IllegalArgumentException e) {
                        LOG.warn("could not read {}: {}", file, e.toString());
                        unread.add(file.getFileName().toString());
                    }
                }
            } catch (IOException e) {
                LOG.warn("could not list {}: {}", folder, e.toString());
                unread.add(folder.getFileName().toString());
            }
        }
        return new Recalled(settings.getString(OPEN, ""), sheets, last, unread);
    }

    private static int number(Path file) {
        Matcher m = NAMED.matcher(file.getFileName().toString());
        return m.matches() ? Integer.parseInt(m.group(1)) : -1;
    }
}
