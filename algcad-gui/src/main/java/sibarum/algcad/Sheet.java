package sibarum.algcad;

import dev.vexelray.gui.core.Feed;
import dev.vexelray.vulkan.present.MipChain;
import sibarum.probe.Log;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.InflaterInputStream;

/**
 * The pictures of the styles, side by side in one, {@code styles.png}. The stack writes a PNG and reads none (FN-26), so this reads
 * the one kind this file is: eight bits, red, green and blue, not interlaced.
 */
final class Sheet {

    static final String FILE = "styles.png";
    private static final Log LOG = Log.of("algcad.styles");
    private static final int CHANNELS = 3;

    /** @param rgba four bytes a pixel, row by row */
    record Pixels(int width, int height, byte[] rgba) {
    }

    /** The pictures, or null when they cannot be read, and then the tiles have their names alone. */
    static Feed read() {
        try (InputStream in = Sheet.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IOException("not there");
            }
            Pixels p = pixels(in.readAllBytes());
            return Feed.still(p.width(), p.height(), true, MipChain.of(p.rgba(), p.width(), p.height()));
        } catch (IOException e) {
            LOG.warn("no pictures of the styles: {} could not be read", FILE, e);
            return null;
        }
    }

    static Pixels pixels(byte[] png) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(png));
        if (in.readLong() != 0x89504E470D0A1A0AL) {
            throw new IOException("not a PNG");
        }
        int width = 0;
        int height = 0;
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        for (int length = in.readInt(), kind = in.readInt(); kind != 0x49454E44; length = in.readInt(), kind = in.readInt()) {   // IEND
            byte[] data = in.readNBytes(length);
            in.readInt();   // its checksum
            if (kind == 0x49484452) {   // IHDR
                DataInputStream head = new DataInputStream(new ByteArrayInputStream(data));
                width = head.readInt();
                height = head.readInt();
                if (head.readByte() != 8 || head.readByte() != 2 || head.readShort() != 0 || head.readByte() != 0) {
                    throw new IOException("not eight bits of red, green and blue");
                }
            } else if (kind == 0x49444154) {   // IDAT
                packed.write(data);
            }
        }
        return new Pixels(width, height, unfiltered(new InflaterInputStream(new ByteArrayInputStream(packed.toByteArray())), width, height));
    }

    /** Each byte is kept as how much it differs from what those beside and above it would lead one to expect. */
    private static byte[] unfiltered(InputStream in, int width, int height) throws IOException {
        byte[] rgba = new byte[width * height * 4];
        int across = width * CHANNELS;
        byte[] above = new byte[across];
        for (int y = 0; y < height; y++) {
            int filter = in.read();
            byte[] row = in.readNBytes(across);
            if (row.length < across) {
                throw new IOException("cut short");
            }
            for (int i = 0; i < across; i++) {
                int left = i < CHANNELS ? 0 : row[i - CHANNELS] & 255;
                int up = above[i] & 255;
                int corner = i < CHANNELS ? 0 : above[i - CHANNELS] & 255;
                row[i] += (byte) switch (filter) {
                    case 1 -> left;
                    case 2 -> up;
                    case 3 -> (left + up) / 2;
                    case 4 -> nearest(left, up, corner);
                    default -> 0;
                };
            }
            for (int x = 0; x < width; x++) {
                System.arraycopy(row, x * CHANNELS, rgba, (y * width + x) * 4, CHANNELS);
                rgba[(y * width + x) * 4 + 3] = (byte) 255;
            }
            above = row;
        }
        return rgba;
    }

    private static int nearest(int left, int up, int corner) {
        int guess = left + up - corner;
        int a = Math.abs(guess - left);
        int b = Math.abs(guess - up);
        int c = Math.abs(guess - corner);
        return a <= b && a <= c ? left : b <= c ? up : corner;
    }

    private Sheet() {
    }
}
