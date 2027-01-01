package pageengine.paint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;
import pageengine.layout.BlockLayout;

/** Tests backgrounds with pictures, round corners, shadows, opacity and hidden overflow. */
class EffectsTest {

    private static final int WHITE = 0xffffff;
    private static final int RED = 0xff0000;
    private static final int BLUE = 0x0000ff;
    /** The picture tile.gif has 20 x 20 pixels: dark at the top left and bottom right, yellow in the other two quarters. */
    private static final int DARK = 0x333333;
    private static final int YELLOW = 0xffcc33;

    @Test
    void repeatsBackgroundsInAllDirections() {
        BufferedImage image = paint("<div style='height:50px;background:url(images/tile.gif) 5px 0'></div>");
        assertColor(image, 5, 0, DARK);
        assertColor(image, 4, 0, YELLOW);
        assertColor(image, 45, 20, DARK);
        assertColor(image, 55, 40, YELLOW);
    }

    @Test
    void repeatsBackgroundsInOneDirectionOrNotAtAll() {
        String box = "<div style='height:60px;background:url(images/tile.gif) center ";
        BufferedImage image = paint(box + "repeat-x'></div>");
        assertColor(image, 0, 20, DARK);
        assertColor(image, 0, 19, WHITE);
        image = paint(box + "repeat-y'></div>");
        assertColor(image, 40, 0, DARK);
        assertColor(image, 39, 0, WHITE);
        image = paint(box + "no-repeat'></div>");
        assertColor(image, 40, 20, DARK);
        assertColor(image, 59, 20, YELLOW);
        assertColor(image, 60, 20, WHITE);
        assertColor(image, 40, 40, WHITE);
    }

    @Test
    void backgroundsStartInsideOfTheBorderButGoOnBelowIt() {
        BufferedImage image = paint("<div style='height:20px;border:10px dotted transparent;background:url(images/tile.gif)'></div>");
        assertColor(image, 10, 10, DARK);
        assertColor(image, 0, 0, DARK);
        assertColor(image, 9, 10, YELLOW);
    }

    @Test
    void backgroundsCanGetTheSizeOfTheBox() {
        String box = "<div style='height:50px;background:url(images/tile.gif) center no-repeat;background-size:";
        BufferedImage image = paint(box + "cover'></div>");
        assertColor(image, 10, 5, DARK);
        assertColor(image, 90, 45, DARK);
        image = paint(box + "contain'></div>");
        assertColor(image, 24, 25, WHITE);
        assertColor(image, 30, 5, DARK);
        image = paint(box + "10px 50%'></div>");
        assertColor(image, 45, 13, DARK);
        assertColor(image, 45, 11, WHITE);
        image = paint(box + "0'></div>");
        assertColor(image, 50, 25, WHITE);
    }

    @Test
    void hugeAndTinyBackgroundsDoNotTakeLong() {
        paint("<div style='height:9000px;background:url(images/tile.gif) 50% 50% / 20000000px'></div>"
                + "<div style='height:9000px;background:url(images/tile.gif) -9999999px 0 / 0.1px'></div>");
    }

    @Test
    void theBackgroundOfTheBodyFillsThePicture() {
        BufferedImage image = paint("<body style='background:url(images/tile.gif)'><p style='margin:30px 0 0'>");
        assertColor(image, 99, 29, YELLOW);
    }

    @Test
    void roundCornersAreCutOff() {
        BufferedImage image = paint("<div style='width:40px;height:40px;background:red;border-radius:20px 0'></div>");
        assertColor(image, 2, 2, WHITE);
        assertColor(image, 39, 0, RED);
        assertColor(image, 37, 37, WHITE);
        assertColor(image, 20, 20, RED);
    }

    @Test
    void roundBordersFollowTheCorner() {
        BufferedImage image = paint("<div style='width:30px;height:30px;border:5px solid red;border-radius:50%'></div>");
        assertColor(image, 2, 2, WHITE);
        assertColor(image, 8, 8, RED);
        assertColor(image, 20, 2, RED);
        assertColor(image, 20, 20, WHITE);
    }

    @Test
    void shadowsLieAroundTheBoxOnly() {
        BufferedImage image = paint("<div style='margin:20px;width:20px;height:20px;box-shadow:5px 5px 0 2px red'></div>");
        assertColor(image, 46, 46, RED);
        assertColor(image, 47, 46, WHITE);
        assertColor(image, 23, 41, RED);
        assertColor(image, 22, 41, WHITE);
        assertColor(image, 30, 30, WHITE);
    }

    @Test
    void blurredShadowsGetWeaker() {
        BufferedImage image = paint("<div style='margin:30px;width:40px;height:40px;box-shadow:0 0 20px black'></div>");
        int near = image.getRGB(71, 50) & 0xff;
        int far = image.getRGB(80, 50) & 0xff;
        assertTrue(near > 110 && near < 150, "" + near);
        assertTrue(far > near && far < 250, "" + far);
        assertColor(image, 92, 50, WHITE);
    }

    @Test
    void innerShadowsLieInsideOfTheBorder() {
        BufferedImage image = paint("<div style='width:40px;height:40px;border:5px solid blue;box-shadow:inset 10px 0 red'></div>");
        assertColor(image, 4, 20, BLUE);
        assertColor(image, 5, 20, RED);
        assertColor(image, 14, 20, RED);
        assertColor(image, 15, 20, WHITE);
    }

    @Test
    void translucentBoxesAreDrawnAsAWhole() {
        BufferedImage image = paint("<div style='height:20px;background:red;opacity:0.5'>"
                + "<div style='height:10px;background:blue'></div></div>");
        assertColor(image, 50, 5, 0x7f7fff);
        assertColor(image, 50, 15, 0xff7f7f);
    }

    @Test
    void invisibleBoxesKeepTheirPlace() {
        BufferedImage image = paint("<div style='height:20px;background:red;opacity:0'></div>");
        assertEquals(20, image.getHeight());
        assertColor(image, 50, 5, WHITE);
    }

    @Test
    void translucentBoxesLieAboveTheOnesAfterThem() {
        BufferedImage image = paint("<div style='height:20px;background:red;opacity:0.999'></div>"
                + "<div style='height:20px;margin-top:-10px;background:blue'></div>");
        assertColor(image, 50, 15, 0xff0000);
    }

    @Test
    void manyTranslucentBoxesInsideOfEachOtherWork() {
        paint("<div style='opacity:0.9;height:3000px'>".repeat(400));
    }

    @Test
    void cutsOffWhatDoesNotFit() {
        BufferedImage image = paint("<div style='overflow:hidden;width:30px;height:30px;border:5px solid blue'>"
                + "<div style='width:90px;height:90px;background:red'></div></div>");
        assertEquals(40, image.getHeight());
        assertColor(image, 34, 34, RED);
        assertColor(image, 35, 20, BLUE);
        assertColor(image, 40, 20, WHITE);
        image = paint("<div style='overflow:hidden;width:30px;height:30px'><div style='opacity:0.999;width:90px;height:90px;"
                + "background:red'></div></div>");
        assertColor(image, 31, 20, WHITE);
        image = paint("<div style='overflow:hidden;width:5px;height:9px;font-size:40px;color:red'>\u2588\u2588</div>");
        assertColor(image, 6, 8, WHITE);
    }

    @Test
    void movedBoxesLieAboveTheOthers() {
        BufferedImage image = paint("<div style='height:20px;background:red;position:relative;top:10px'></div>"
                + "<div style='height:20px;background:blue'></div>");
        assertColor(image, 50, 5, WHITE);
        assertColor(image, 50, 29, RED);
        assertColor(image, 50, 30, BLUE);
    }

    private static BufferedImage paint(String page) {
        PageFiles files = PageFiles.nextTo(Path.of("pages/page.html"));
        return Painter.paint(BlockLayout.layOut(HtmlParser.parse("<style>body { margin: 0 }</style>" + page), files, 100), 100);
    }

    /** Colors can differ by one because of rounding. */
    private static void assertColor(BufferedImage image, int x, int y, int expected) {
        int actual = image.getRGB(x, y) & WHITE;
        for (int shift = 0; shift < 24; shift += 8) {
            if (Math.abs((actual >> shift & 0xff) - (expected >> shift & 0xff)) > 1) {
                assertEquals("%06x".formatted(expected), "%06x".formatted(actual), "at " + x + "," + y);
            }
        }
    }
}
