package sibarum.algcad.core;

import dev.vexelray.runtime.home.Settings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sibarum.algcad.core.PanelMessages.KeepWidth;
import sibarum.algcad.core.PanelMessages.KeptWidth;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class WidthsTest {

    @TempDir
    Path home;

    @Test
    void aWidthIsThereNextTime() {
        Path file = home.resolve("settings.properties");
        Widths widths = new Widths(Settings.at(file));
        assertEquals(new KeptWidth(""), widths.run(new KeepWidth("a", 412.5f)));
        assertEquals(new KeptWidth(""), widths.run(new KeepWidth("b", 0)), "no width, so not kept");
        assertEquals(412.5f, Widths.of(Settings.at(file), "a"));
        assertEquals(0, Widths.of(Settings.at(file), "b"));
    }

    @Test
    void whatIsNoWidthIsNone() {
        Settings settings = Settings.at(home.resolve("settings.properties"));
        for (String bad : new String[] {"wide", "-300", "NaN", "Infinity"}) {
            assertEquals(0, Widths.of(settings.putString("a.width", bad), "a"), bad);
        }
    }

    @Test
    void oneThatCannotBeWrittenSaysSo() throws Exception {
        Path inTheWay = Files.writeString(home.resolve("file"), "");
        assertNotEquals("", new Widths(Settings.at(inTheWay.resolve("settings.properties"))).run(new KeepWidth("a", 400)).problem());
    }
}
