package sibarum.algcad.core;

import dev.vexelray.runtime.home.Settings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sibarum.algcad.core.DisplayMessages.KeepStyle;
import sibarum.algcad.core.DisplayMessages.KeptStyle;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class StylesTest {

    @TempDir
    Path home;

    @Test
    void aStyleIsThereNextTime() {
        Path file = home.resolve("settings.properties");
        assertEquals(Style.GLOW, Styles.of(Settings.at(file)), "none was chosen yet");
        assertEquals(new KeptStyle(""), new Styles(Settings.at(file)).run(new KeepStyle(Style.DEPTH)));
        assertEquals(Style.DEPTH, Styles.of(Settings.at(file)));
    }

    /** One a later version wrote, or a person. */
    @Test
    void whatIsNoStyleIsGlow() {
        assertEquals(Style.GLOW, Styles.of(Settings.at(home.resolve("s.properties")).putString("display.style", "FOG")));
    }

    @Test
    void oneThatCannotBeWrittenSaysSo() throws Exception {
        Path inTheWay = Files.writeString(home.resolve("file"), "");
        assertNotEquals("", new Styles(Settings.at(inTheWay.resolve("settings.properties"))).run(new KeepStyle(Style.SOLID)).problem());
    }
}
