package pageengine.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;
import pageengine.layout.BlockLayout;

class PainterTest {

    private static final int WHITE = 0xffffff;
    private static final int RED = 0xff0000;
    private static final int BLUE = 0x0000ff;

    @Test
    void paintsBackgroundsInTheirBoxes() {
        BufferedImage image = paint("<div style='margin:5px;width:10px;height:8px;background-color:red'></div>");
        assertEquals(18, image.getHeight());
        assertBox(image, RED, 5, 5, 15, 13);
    }

    @Test
    void paintsChildrenOverTheirParents() {
        BufferedImage image = paint("<div style='height:20px;background-color:blue'>"
                + "<div style='width:10px;height:10px;background-color:red'></div></div>");
        assertColor(image, 9, 9, RED);
        assertColor(image, 10, 9, BLUE);
    }

    @Test
    void fillsThePictureWithTheBackgroundOfTheBody() {
        BufferedImage image = paint("<body style='background-color:red;width:10px'><div style='height:20px'></div>");
        assertColor(image, 99, 19, RED);
        image = paint("<html style='background-color:blue'><body style='background-color:red;width:10px;height:5px'>");
        assertColor(image, 99, 2, BLUE);
        assertColor(image, 9, 4, RED);
    }

    @Test
    void paintsBordersOutsideOfThePadding() {
        BufferedImage image = paint("<div style='width:10px;height:10px;border:2px solid red;padding:3px'></div>");
        assertBox(image, RED, 0, 0, 20, 2);
        assertBox(image, RED, 0, 2, 2, 20);
        assertColor(image, 19, 19, RED);
        assertColor(image, 2, 2, WHITE);
        assertColor(image, 17, 17, WHITE);
    }

    @Test
    void dividesCornersBetweenTwoColors() {
        BufferedImage image = paint("<div style='width:10px;height:10px;border:10px solid red;border-left-color:blue'></div>");
        assertColor(image, 8, 2, RED);
        assertColor(image, 2, 8, BLUE);
        assertColor(image, 2, 22, BLUE);
        assertColor(image, 8, 28, RED);
    }

    @Test
    void leavesGapsInSomeBorders() {
        BufferedImage image = paint("<div style='border-top:6px double red'></div>");
        assertArrayEquals(new int[] {RED, RED, WHITE, WHITE, RED, RED}, column(image, 50, 0, 6));
        image = paint("<div style='border-left:2px dashed red;height:26px'></div>");
        assertArrayEquals(new int[] {RED, RED, RED, RED, RED, RED, WHITE, WHITE, WHITE, WHITE, RED}, column(image, 1, 0, 11));
        image = paint("<div style='border-left:1px dotted red;height:5px'></div>");
        assertArrayEquals(new int[] {RED, WHITE, RED, WHITE, RED}, column(image, 0, 0, 5));
        image = paint("<div style='border-left:1px dotted red;height:6px'></div>");
        assertArrayEquals(new int[] {RED, WHITE, WHITE, RED, WHITE, RED}, column(image, 0, 0, 6));
        image = paint("<div style='border-top:7px double red'></div>");
        assertArrayEquals(new int[] {RED, RED, WHITE, WHITE, WHITE, RED, RED}, column(image, 50, 0, 7));
        image = paint("<div style='border-left:3px dashed red;height:2px'></div>");
        assertArrayEquals(new int[] {RED, RED}, column(image, 1, 0, 2));
    }

    @Test
    void paintsDashesOnEverySide() {
        BufferedImage image = paint("<div style='width:34px;height:34px;border:3px dashed blue;margin:5px'></div>");
        for (int i = 0; i < 40; i++) {
            int top = image.getRGB(5 + i, 6);
            assertEquals(top, image.getRGB(5 + i, 43), "bottom at " + i);
            assertEquals(top, image.getRGB(6, 5 + i), "left at " + i);
            assertEquals(top, image.getRGB(43, 5 + i), "right at " + i);
        }
        assertColor(image, 5, 5, BLUE);
        assertColor(image, 10, 6, BLUE);
        assertColor(image, 11, 6, WHITE);
        assertColor(image, 12, 6, WHITE);
        assertColor(image, 20, 20, WHITE);
        assertColor(image, 44, 44, BLUE);
        assertColor(image, 45, 44, WHITE);
    }

    @Test
    void paintsTheVisiblePartOfWhatIsPartlyOutside() {
        for (String content : new String[] {"<p style='margin:0'>one two three" + "fourfivesix".repeat(20),
                "<div style='border:4px dotted red;width:700px;height:30px'></div>"}) {
            BufferedImage all = paint("<div style='width:900px'>" + content + "</div>", 900);
            BufferedImage part = paint("<div style='width:900px;margin-left:-130px'>" + content + "</div>", 100);
            for (int y = 0; y < part.getHeight(); y++) {
                for (int x = 0; x < 100; x++) {
                    assertColor(part, x, y, all.getRGB(x + 130, y) & WHITE);
                }
            }
        }
    }

    @Test
    void paintsHorizontalRulesAsTwoThinLines() {
        BufferedImage image = paint("<hr style='margin:0'>");
        assertArrayEquals(new int[] {0x9a9a9a, 0xeeeeee}, column(image, 50, 0, 2));
    }

    @Test
    void doesNotPaintTransparentBorders() {
        BufferedImage image = paint("<div style='height:10px;border:5px solid transparent;background-color:red'></div>");
        assertBox(image, RED, 0, 0, 100, 20);
    }

    @Test
    void paintsTextInItsColorOnTheBaseline() {
        BufferedImage image = paint("<div style='color:red;font-size:40px'>H</div>");
        // The stem of the letter is a few pixels wide, and stands on the baseline at 36 pixels.
        assertColor(image, 5, 20, RED);
        assertColor(image, 5, 35, RED);
        assertColor(image, 5, 36, WHITE);
        assertColor(image, 15, 12, WHITE);
        assertNotEquals(WHITE, image.getRGB(15, 22) & WHITE);
    }

    @Test
    void paintsTextOverLaterBlocks() {
        BufferedImage image = paint("<div style='color:red;font-size:40px;height:10px'>H</div>"
                + "<div style='height:40px;background-color:blue'></div>");
        assertColor(image, 5, 25, RED);
        assertColor(image, 50, 25, BLUE);
    }

    @Test
    void movesJustifiedWordsApart() {
        String text = "<div style='font-size:20px;width:90px;text-align:%s'>l l l llllllllllllllll</div>";
        assertEquals(WHITE, paint(text.formatted("left")).getRGB(87, 10) & WHITE);
        assertNotEquals(WHITE, paint(text.formatted("justify")).getRGB(87, 10) & WHITE);
    }

    @Test
    void paintsBoxesOfInlineElementsBehindTheirText() {
        BufferedImage image = paint("<b style='background-color:blue;color:red;padding:0 10px;font-size:40px'>H</b>");
        assertColor(image, 1, 20, BLUE);
        assertColor(image, 15, 20, RED);
    }

    @Test
    void drawsLinesAlongTheText() {
        String page = "<div style='font-size:40px;color:white;text-decoration:red %s'>&nbsp;&nbsp;&nbsp;&nbsp;</div>";
        assertBox(paint(page.formatted("underline")), RED, 0, 38, 44, 42);
        // An overline is above the letters, so that only the next line has room for it.
        assertBox(paint("<br>" + page.formatted("overline")), RED, 0, 14, 44, 18);
        assertBox(paint(page.formatted("line-through")), RED, 0, 22, 44, 26);
        BufferedImage twice = paint(page.formatted("underline double"));
        assertBox(twice, RED, 0, 38, 44, 42);
        assertBox(twice, RED, 0, 43, 44, 45);
    }

    @Test
    void drawsDashesAndDotsAlongTheText() {
        String page = "<div style='font-size:20px;text-decoration:underline red %s'>&nbsp;&nbsp;&nbsp;&nbsp;</div>";
        BufferedImage dashes = paint(page.formatted("dashed"));
        assertBox(dashes, RED, 0, 19, 6, 21);
        assertColor(dashes, 7, 19, WHITE);
        BufferedImage dots = paint(page.formatted("dotted"));
        assertBox(dots, RED, 0, 19, 2, 21);
        assertBox(dots, RED, 4, 19, 6, 21);
    }

    @Test
    void leavesGapsInTheUnderlineForLetters() {
        BufferedImage image = paint("<div style='font-size:40px;color:blue;text-decoration:underline red'>lpl</div>");
        int[] row = image.getRGB(0, 40, 60, 1, null, 0, 60);
        // The stem of the "p" is at 11.5 to 15 pixels, and the line ends 4 pixels before and after it.
        assertEquals(RED, row[6] & WHITE);
        assertEquals(WHITE, row[9] & WHITE);
        assertEquals(BLUE, row[13] & WHITE);
        assertEquals(WHITE, row[17] & WHITE);
        assertEquals(RED, row[21] & WHITE);
    }

    @Test
    void keepsTheColorOfTheLineInsideOfOtherElements() {
        BufferedImage image = paint("<div style='font-size:40px;text-decoration:underline red'>"
                + "<span style='color:blue;text-decoration:none'>&nbsp;</span></div>");
        assertColor(image, 5, 40, RED);
    }

    @Test
    void mixesTranslucentColorsWithWhatIsBelow() {
        BufferedImage image = paint("<body style='background-color:rgba(0,0,0,0.2)'>"
                + "<div style='height:10px;border-left:5px solid rgba(255,0,0,0.5);background-color:rgba(255,0,0,0)'></div>");
        assertColor(image, 50, 5, 0xcccccc);
        assertColor(image, 2, 5, 0xe66666);
    }

    @Test
    void makesAPictureOfNothing() {
        assertEquals(1, paint("").getHeight());
        assertEquals(1, paint("<html style='display:none'>").getHeight());
    }

    private static BufferedImage paint(String page) {
        return paint(page, 100);
    }

    private static BufferedImage paint(String page, int width) {
        String css = "<style>body { margin: 0 }</style>";
        return Painter.paint(BlockLayout.layOut(HtmlParser.parse(css + page), PageFiles.NONE, width), width);
    }

    private static void assertColor(BufferedImage image, int x, int y, int color) {
        assertEquals("%06x".formatted(color), "%06x".formatted(image.getRGB(x, y) & WHITE), "at " + x + "," + y);
    }

    /** Checks that the box has the color, and that the pixels around its corners are white. */
    private static void assertBox(BufferedImage image, int color, int left, int top, int right, int bottom) {
        for (int y = top; y < bottom; y++) {
            for (int x = left; x < right; x++) {
                assertColor(image, x, y, color);
            }
        }
        if (left > 0) {
            assertColor(image, left - 1, top, WHITE);
        }
        if (right < image.getWidth() && bottom < image.getHeight()) {
            assertColor(image, right, bottom, WHITE);
        }
    }

    private static int[] column(BufferedImage image, int x, int top, int bottom) {
        int[] colors = new int[bottom - top];
        for (int y = top; y < bottom; y++) {
            colors[y - top] = image.getRGB(x, y) & WHITE;
        }
        return colors;
    }
}
