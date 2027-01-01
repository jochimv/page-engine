package pageengine.image;

import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * A picture that a page uses. Of a moving picture, this is the first frame.
 *
 * @param pixels always with an alpha channel
 */
public record Picture(BufferedImage pixels) {

    /** Larger pictures would need too much memory. */
    private static final long MAX_PIXELS = 50_000_000;

    /** Reads a PNG, JPEG or GIF file. Returns null if the bytes are something else, damaged, or too large. */
    static Picture read(byte[] file) {
        try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                boolean tooLarge = (long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS;
                return tooLarge ? null : new Picture(withAlpha(reader.read(0)));
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            // Java's readers also throw runtime exceptions for damaged files.
            return null;
        }
    }

    public int width() {
        return pixels.getWidth();
    }

    public int height() {
        return pixels.getHeight();
    }

    private static BufferedImage withAlpha(BufferedImage image) {
        BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        if (image.getColorModel().getColorSpace().getType() == ColorSpace.TYPE_GRAY) {
            copyGray(image.getRaster(), image.getSampleModel().getSampleSize(0), result);
        } else {
            for (int y = 0; y < image.getHeight(); y++) {
                int[] row = image.getRGB(0, y, image.getWidth(), 1, null, 0, image.getWidth());
                result.setRGB(0, y, row.length, 1, row, 0, row.length);
            }
        }
        return result;
    }

    /** Java would make gray pictures lighter, because it does not take their values as those of a screen. */
    private static void copyGray(Raster source, int bits, BufferedImage target) {
        int max = (1 << bits) - 1;
        for (int y = 0; y < target.getHeight(); y++) {
            for (int x = 0; x < target.getWidth(); x++) {
                int gray = source.getSample(x, y, 0) * 255 / max;
                int alpha = source.getNumBands() > 1 ? source.getSample(x, y, 1) * 255 / max : 255;
                target.setRGB(x, y, alpha << 24 | gray * 0x010101);
            }
        }
    }
}
