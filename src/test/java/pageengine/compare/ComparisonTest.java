package pageengine.compare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import pageengine.html.Element;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;
import pageengine.layout.BlockLayout;

/** Tests what happens with the answers of Chrome, without starting it. */
class ComparisonTest {

    private static final String PAGE = "<body style='margin:0'><div style='height:10px'></div><b></b>";
    private static final Box ROOT = new Box(0, 0, 100, 10);

    @Test
    void acceptsBlocksThatAreUpToOnePixelAway() {
        PageResult result = compare(ROOT, ROOT, new Box(1, 0, 99, 9.5), null);
        assertTrue(result.isGood());
        assertEquals(3, result.blocks());
        assertEquals(1, result.largestDistance());
    }

    @Test
    void findsMisplacedBlocks() {
        PageResult result = compare(ROOT, ROOT, new Box(0, 0, 100, 11.5), null);
        assertFalse(result.isGood());
        assertEquals(1.5, result.largestDistance());
        assertEquals("<div> ", result.misplaced().get(0).element());
    }

    @Test
    void findsBlocksThatChromeDoesNotShow() {
        PageResult result = compare(ROOT, ROOT, null, null);
        assertEquals(1, result.misplaced().size());
        assertTrue(ReportPage.write(List.of(result), 100).contains("not shown"));
    }

    @Test
    void reportsPagesWithOtherElements() {
        PageResult result = compare(ROOT, ROOT);
        assertFalse(result.isGood());
        assertTrue(ReportPage.write(List.of(result), 100).contains("the engine reads 4 elements from this page, and Chrome 2"));
    }

    @Test
    void readsBoxes() {
        assertEquals(new Box(1, -2.5, 3, 0), Box.parse("1 -2.5 3 0"));
        assertEquals(null, Box.parse("-"));
    }

    @Test
    void marksDifferentPixels() {
        BufferedImage white = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 4; i++) {
            white.setRGB(i % 2, i / 2, 0xffffff);
        }
        BufferedImage other = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        other.setData(white.getData());
        other.setRGB(1, 0, 0x00ffff);
        PictureDifference difference = PictureDifference.between(white, other);
        assertEquals(0.25, difference.share());
        assertEquals(0xffff0000, difference.image().getRGB(1, 0));
        assertEquals(0xffffffff, difference.image().getRGB(0, 0));
        assertEquals(0, PictureDifference.between(white, white).share());
    }

    @Test
    void startsTheReportWithASummary() {
        List<PageResult> results = List.of(compare(ROOT, ROOT, ROOT, null), compare(ROOT, ROOT, null, null));
        String summary = "On 1 of 2 pages, all blocks are at most 1 px away from where Chrome puts them.";
        assertEquals(summary, PageResult.summary(results));
        assertTrue(ReportPage.write(results, 100).contains("<p class=bad>" + summary));
        assertTrue(ReportPage.write(results.subList(0, 1), 100).contains("<p class=good>On 1 of 1 pages"));
    }

    @Test
    void escapesNamesInTheReport() {
        String report = ReportPage.write(List.of(new PageResult("a<b>&", 0.5, 1, List.of(), 0, null)), 100);
        assertTrue(report.contains("a&lt;b>&amp;"));
        assertFalse(report.contains("a<b>"));
    }

    private static PageResult compare(Box... chromeBoxes) {
        Element html = HtmlParser.parse(PAGE);
        return Comparison.compareBlocks("page", html, BlockLayout.layOut(html, PageFiles.NONE, 100), Arrays.asList(chromeBoxes), 0);
    }
}
