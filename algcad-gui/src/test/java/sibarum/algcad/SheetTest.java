package sibarum.algcad;

import org.junit.jupiter.api.Test;
import sibarum.algcad.core.Style;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SheetTest {

    /** As the JDK reads it, which the application does not ask, for the sake of its native image. */
    @Test
    void thePicturesAreReadAsTheyAre() throws Exception {
        byte[] png = Sheet.class.getResourceAsStream(Sheet.FILE).readAllBytes();
        BufferedImage expected = ImageIO.read(new ByteArrayInputStream(png));
        Sheet.Pixels p = Sheet.pixels(png);
        assertEquals(expected.getWidth(), p.width());
        assertEquals(expected.getHeight(), p.height());
        assertEquals(p.width(), p.height() * Style.values().length, "a square for each style");
        for (int y = 0; y < p.height(); y++) {
            for (int x = 0; x < p.width(); x++) {
                int i = (y * p.width() + x) * 4;
                int rgb = (p.rgba()[i + 3] & 255) << 24 | (p.rgba()[i] & 255) << 16 | (p.rgba()[i + 1] & 255) << 8 | p.rgba()[i + 2] & 255;
                assertEquals(expected.getRGB(x, y), rgb, "at " + x + ", " + y);
            }
        }
    }

    @Test
    void anotherFileIsRefused() {
        assertThrows(IOException.class, () -> Sheet.pixels(new byte[40]));
    }
}
