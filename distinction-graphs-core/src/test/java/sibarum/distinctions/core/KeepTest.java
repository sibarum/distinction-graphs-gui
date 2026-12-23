package sibarum.distinctions.core;

import dev.vexelray.runtime.home.Settings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sibarum.distinctions.core.KeepMessages.Keep;
import sibarum.distinctions.core.KeepMessages.Kept;
import sibarum.distinctions.core.KeepMessages.Recall;
import sibarum.distinctions.core.KeepMessages.Recalled;
import sibarum.distinctions.core.graph.Build;
import sibarum.distinctions.core.graph.Graph;
import sibarum.distinctions.core.graph.Value;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The person's own graphs on the disk, in a folder of the test's own. */
class KeepTest {

    @TempDir
    Path home;

    private Settings settings() {
        return Settings.at(home.resolve("settings.properties"));
    }

    private Recalled recall() {
        return new ReadGraphs(settings()).run(new Recall());
    }

    @Test
    void everyExampleIsReadBackAsItWasWritten() {
        for (Examples.Example e : Examples.ALL) {
            Sheet s = e.sheet().keyed("mine-1").withExchanged(Set.of(0));
            assertEquals(s, GraphFile.read("mine-1", GraphFile.write(s)));
        }
    }

    /** Where the person put a place is kept as theirs, and a file from before that was kept reads as nobody's. */
    @Test
    void whatWasPlacedByHandIsReadBackSo() {
        Sheet s = Examples.of("golden").sheet().keyed("mine-1");
        for (int place : List.of(0, 2)) {
            s = s.withGraph(s.graph().with(place, p -> p.placed(true)));
        }
        assertTrue(GraphFile.write(s).contains("placed given 1 label sum"));
        assertEquals(s, GraphFile.read("mine-1", GraphFile.write(s)));
        assertFalse(GraphFile.read("mine-1", "distinction-graph 1\nplace 0 at 0.5 0.5 given 1 label placed").graph().place(0).placed());
    }

    /** What a joined place remembers is kept, however deep, so parting works in the next run too. */
    @Test
    void whatWasJoinedIsReadBackSo() {
        Graph g = Examples.of("golden").sheet().graph();
        Graph four = Build.place(Build.place(g).graph()).graph();
        int x = four.places().get(four.places().size() - 2).id();
        int y = four.places().get(four.places().size() - 1).id();
        Graph two = Build.join(Build.join(four, y, 1).graph(), x, y).graph();
        Graph all = Build.join(two, 2, x).graph();
        Sheet s = Examples.of("golden").sheet().keyed("mine-1").withGraph(all);
        String text = GraphFile.write(s);
        assertTrue(text.startsWith("distinction-graph 2\n") && text.contains("\njoined 2 before 1 uses ") && text.contains("\nwithin 2 "), text);
        assertEquals(s, GraphFile.read("mine-1", text));
        assertEquals(two.distinctions(), Build.part(GraphFile.read("mine-1", text).graph(), 2).distinctions());
        assertTrue(GraphFile.write(s.withGraph(g)).startsWith("distinction-graph 1\n"), "one with nothing joined is as it was");
        for (String line : List.of("joined 0", "joined 0 uses", "joined 5 uses was 7 at 0 0 label b", "within 1 uses was 7 at 0 0 label b",
                "joined 0 uses 3? was 7 at 0 0 label b", "joined 0 before x uses was 7 at 0 0 label b")) {
            assertThrows(IllegalArgumentException.class,
                    () -> GraphFile.read("mine-1", "distinction-graph 2\nplace 0 at 0 0 label a\n" + line), line);
        }
    }

    /** Anything a person may type is the same value when it is read back, however it was typed. */
    @Test
    void everyValueTypedIsReadBack() {
        for (String typed : List.of("3", "-2/3", "0.5", "i", "-2i", "√2", "3√8/6", "√999999999989", "0.12345678901234567890",
                "1234567890123456789012345678901234567890.12345678901234567890/1234567890123456789012345678901234567891")) {
            Value v = Value.parse(typed).orElseThrow();
            assertEquals(v, Value.stored(v.toString()).orElseThrow(), typed);
        }
    }

    @Test
    void whatWasKeptComesBackAndWhatWasRemovedDoesNot() {
        Sheet one = Examples.of("golden").sheet().keyed("mine-1");
        Sheet ten = Examples.of("clash").sheet().keyed("mine-10").named("Ten label at 1");
        Sheet two = Examples.of("root").sheet().keyed("mine-2");
        assertEquals(new Kept(Set.of(), ""),
                new WriteGraphs(settings()).run(new Keep("mine-2", List.of(ten, two, one), Set.of("mine-7"))));
        assertEquals(new Recalled("mine-2", List.of(one, two, ten), 10, List.of()), recall());
        new WriteGraphs(settings()).run(new Keep("golden", List.of(), Set.of("mine-10")));
        assertEquals(new Recalled("golden", List.of(one, two), 2, List.of()), recall());
    }

    /** One that is not a graph is named, left as it was, and its number is not used again. */
    @Test
    void whatCannotBeReadIsSaidAndLeftAlone() throws IOException {
        Path folder = Files.createDirectories(home.resolve("graphs"));
        Path bad = Files.writeString(folder.resolve("mine-4.graph.txt"), "distinction-graph 1\nplace 0 at 2 0 label a\n");
        Files.writeString(folder.resolve("notes.txt"), "mine");
        assertEquals(new Recalled("", List.of(), 4, List.of("mine-4.graph.txt")), recall());
        assertTrue(Files.readString(bad).contains("at 2 0"));
    }

    @Test
    void whatIsWrongInAFileIsAlwaysTheSameKindOfFailure() {
        for (String line : List.of("place", "place 0", "place 0 at 1", "place x at 0 0 label a", "place 0 at 0 0 given label a", "place 0 at 0 0 placed 3 label a",
                "place 0 at NaN 0 label a", "place 0 at 0 0 given 1/0 label a", "distinction 0 sides 0 1", "distinction 0",
                "distinction 0 sides 0 0 + ", "distinction 0 sides 0 0 - 0", "distinction 0 sides 5 5 + 5", "exchanged", "what 1",
                "place 1 at 0 0 label a\nplace 1 at 0 0 label b")) {
            assertThrows(IllegalArgumentException.class, () -> GraphFile.read("mine-1", "distinction-graph 1\n" + line), line);
        }
        assertThrows(IllegalArgumentException.class, () -> GraphFile.read("mine-1", ""));
    }

    @Test
    void aWriteThatDoesNotLandIsAnAnswer() throws IOException {
        Files.writeString(home.resolve("graphs"), "a file where the folder should be");
        Kept k = new WriteGraphs(settings()).run(new Keep("", List.of(Examples.of("root").sheet().keyed("mine-1")), Set.of()));
        assertEquals(Set.of("mine-1"), k.failed());
        assertFalse(k.problem().isEmpty());
    }
}
