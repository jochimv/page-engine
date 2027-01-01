package pageengine.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class PictureScalerTest {

    private static final int BLACK = 0xff000000;
    private static final int WHITE = 0xffffffff;

    @Test
    void keepsThePixelsWithoutANewSize() {
        assertArrayEquals(new int[] {BLACK, 0x80ff0000, WHITE}, scale(3, BLACK, 0x80ff0000, WHITE));
    }

    @Test
    void mixesNeighborsInALargerPicture() {
        assertArrayEquals(new int[] {BLACK, 0xff404040, 0xffbfbfbf, WHITE}, scale(4, BLACK, WHITE));
    }

    @Test
    void usesAllPixelsForASmallerPicture() {
        assertArrayEquals(new int[] {0xff808080}, scale(1, BLACK, WHITE));
        assertArrayEquals(new int[] {0xff808080}, scale(1, BLACK, WHITE, BLACK, WHITE));
    }

    @Test
    void transparentPixelsDoNotChangeTheColor() {
        assertArrayEquals(new int[] {0x80ffffff}, scale(1, 0x00000000, WHITE));
        assertArrayEquals(new int[] {0}, scale(1, 0x00ffffff, 0x00ffffff));
    }

    @Test
    void makesOnlyThePartThatIsNeeded() {
        BufferedImage source = image(BLACK, WHITE);
        BufferedImage part = PictureScaler.scale(source, 1_000_000_000, 1_000_000_000, new Rectangle(999_999_990, 5, 10, 2));
        assertEquals(10, part.getWidth());
        assertEquals(WHITE, part.getRGB(9, 1));
    }

    private static int[] scale(int width, int... pixels) {
        BufferedImage result = PictureScaler.scale(image(pixels), width, 1, new Rectangle(width, 1));
        return result.getRGB(0, 0, width, 1, null, 0, width);
    }

    private static BufferedImage image(int... pixels) {
        BufferedImage image = new BufferedImage(pixels.length, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, pixels.length, 1, pixels, 0, pixels.length);
        return image;
    }
}
