package sibarum.algcad.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sibarum.algcad.core.FileMessages.Fetch;
import sibarum.algcad.core.FileMessages.Fetched;
import sibarum.algcad.core.FileMessages.Write;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FetchesTest {

    @TempDir
    Path folder;

    private Fetched fetch(Path file) {
        return new Fetches().run(new Fetch(file.toString()));
    }

    @Test
    void whatIsWrittenIsReadBack() {
        for (String lines : new String[] {"", "a: x² ≤ 1", "# two\na: x² ≤ 1\n"}) {
            Path file = folder.resolve("a.txt");
            assertEquals("", new Writes().run(new Write(1, file.toString(), lines)).problem());
            assertEquals(new Fetched(file.toString(), lines, ""), fetch(file));
        }
    }

    @Test
    void linesEndAsTheyDoAnywhere() throws Exception {
        Path file = Files.writeString(folder.resolve("a.txt"), "\uFEFFa\r\nb\r\n");
        assertEquals("a\nb", fetch(file).lines());
    }

    @Test
    void whatIsNoDrawingSaysSo() throws Exception {
        assertTrue(fetch(Files.write(folder.resolve("a.png"), new byte[] {(byte) 0x89, 'P', (byte) 0xff})).problem().endsWith("not text."));
        assertTrue(fetch(Files.write(folder.resolve("b.txt"), new byte[300 * 1024])).problem().endsWith("too long to be a drawing."));
        assertTrue(fetch(folder.resolve("none.txt")).problem().startsWith("Could not open"));
        assertTrue(new Writes().run(new Write(1, folder.toString(), "a")).problem().startsWith("Could not save"));
    }
}
