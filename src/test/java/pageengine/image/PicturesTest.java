package pageengine.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pageengine.html.PageFiles;

class PicturesTest {

    @TempDir
    private Path folder;

    @Test
    void readsTheThreeFormats() throws IOException {
        for (String format : new String[] {"png", "jpg", "gif"}) {
            BufferedImage image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, 3, 2, new int[] {0xff0000, 0xff0000, 0xff0000, 0xff0000, 0xff0000, 0xff0000}, 0, 3);
            Picture picture = Picture.read(encode(image, format));
            assertEquals(3, picture.width());
            assertEquals(2, picture.height());
            // JPEG files only store nearly the same color.
            assertEquals(0xfff00000, picture.pixels().getRGB(1, 1) & 0xfff0f0f0, format);
        }
    }

    @Test
    void keepsTransparencyAndGrayValues() throws IOException {
        BufferedImage clear = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        clear.setRGB(0, 0, 0x80112233);
        assertEquals(0x80112233, Picture.read(encode(clear, "png")).pixels().getRGB(0, 0));
        for (int type : new int[] {BufferedImage.TYPE_BYTE_GRAY, BufferedImage.TYPE_USHORT_GRAY}) {
            BufferedImage gray = new BufferedImage(1, 1, type);
            gray.getRaster().setSample(0, 0, 0, type == BufferedImage.TYPE_BYTE_GRAY ? 0x64 : 0x6464);
            assertEquals(0xff646464, Picture.read(encode(gray, "png")).pixels().getRGB(0, 0));
        }
    }

    @Test
    void damagedFilesGiveNoPictureAndNoError() throws IOException {
        assertNull(Picture.read(new byte[0]));
        assertNull(Picture.read("<svg>".getBytes()));
        Random random = new Random(1);
        for (String name : new String[] {"hills.jpg", "leaf.png", "tile.gif"}) {
            byte[] file = Files.readAllBytes(Path.of("pages/images", name));
            for (int i = 0; i < 100; i++) {
                byte[] damaged = Arrays.copyOf(file, 1 + random.nextInt(file.length));
                damaged[random.nextInt(damaged.length)] = (byte) random.nextInt();
                Picture.read(damaged);
            }
        }
    }

    @Test
    void doesNotReadHugePictures() throws IOException {
        byte[] file = encode(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "gif");
        // The size of the whole picture and of its frame, which would be 65535 x 65535 pixels.
        Arrays.fill(file, 6, 10, (byte) 0xff);
        int frame = file.length;
        do {
            frame--;
        } while (file[frame] != 0x2c);
        Arrays.fill(file, frame + 5, frame + 9, (byte) 0xff);
        assertNull(Picture.read(file));
    }

    @Test
    void readsEachFileOnce() throws IOException {
        Files.write(folder.resolve("a.png"), encode(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png"));
        Pictures pictures = new Pictures(PageFiles.nextTo(folder.resolve("page.html")));
        assertSame(pictures.find("a.png"), pictures.find("a.png"));
        assertNull(pictures.find("missing.png"));
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, format, output);
        return output.toByteArray();
    }
}
