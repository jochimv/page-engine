package pageengine.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;

/** All pages here show a picture of 200 x 100 pixels in a window that is 800 pixels wide. */
class PictureLayoutTest {

    @TempDir
    private Path folder;

    @BeforeEach
    void createPicture() throws IOException {
        ImageIO.write(new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB), "png", folder.resolve("a.png").toFile());
    }

    @Test
    void usesTheSizeOfThePicture() {
        assertSize(200, 100, "");
    }

    @Test
    void keepsTheProportionsWithOneGivenSize() {
        assertSize(50, 25, "width: 50px");
        assertSize(50, 25, "height: 25px");
        assertSize(400, 200, "width: 50%");
        assertSize(50, 70, "width: 50px; height: 70px");
        assertSize(200, 100, "height: 50%");
    }

    @Test
    void limitsKeepTheProportionsIfPossible() {
        assertSize(50, 25, "max-width: 50px");
        assertSize(50, 25, "max-width: 50px; max-height: 60px");
        assertSize(400, 200, "min-width: 400px; min-height: 60px");
        assertSize(300, 50, "min-width: 300px; max-height: 50px");
        assertSize(100, 30, "width: 100px; max-height: 30px");
        assertSize(150, 300, "height: 300px; max-width: 150px");
    }

    @Test
    void borderAndPaddingAreAddedOrIncluded() {
        assertSize(220, 120, "border: 4px solid; padding: 6px");
        assertSize(100, 60, "border: 4px solid; padding: 6px; width: 100px; box-sizing: border-box");
    }

    @Test
    void attributesGiveASizeThatRulesCanChange() {
        assertEquals("60.0 x 30.0", size("<img src=a.png width=60>"));
        assertEquals("400.0 x 7.5", size("<img src=a.png width='50%' height=' 7.5px'>"));
        assertEquals("200.0 x 100.0", size("<img src=a.png width=-5 height=x>"));
        assertEquals("200.0 x 100.0", size("<style>* { width: auto }</style><img src=a.png width=60>"));
    }

    @Test
    void picturesStandOnTheBaselineOfTheirLine() {
        Line line = firstLine("<img src=a.png>");
        BlockBox box = pictureIn(line);
        assertEquals(line.baseline(), box.y() + box.height());
        assertTrue(line.height() > 100);
    }

    @Test
    void picturesCanBeBlocks() {
        BlockBox body = body("<img src=a.png style='display: block; margin: 0 auto'>");
        BlockBox picture = (BlockBox) body.contents().get(0);
        assertEquals(300, picture.x());
        assertEquals(100, body.height());
    }

    @Test
    void missingPicturesShowTheirDescription() {
        Line line = firstLine("<img src=b.png alt='A hill'>");
        assertTrue(line.fragments().stream().anyMatch(part -> part instanceof Fragment.Text text && text.text().equals("A hill")));
        assertEquals(0, body("<img src=b.png><img alt=''><img src=b.png style='display: none' alt=x>").height());
    }

    @Test
    void boxesFitAroundPictures() {
        assertEquals(200, pictureIn(firstLine("<div style='display: inline-block'><img src=a.png></div>")).width());
        assertEquals(60, pictureIn(firstLine("<div style='display: inline-block'><img src=a.png width=60></div>")).width());
    }

    private void assertSize(double width, double height, String style) {
        assertEquals(width + " x " + height, size("<img src=a.png style='" + style + "'>"), style);
    }

    private String size(String page) {
        BlockBox box = pictureIn(firstLine(page));
        return box.width() + " x " + box.height();
    }

    private static BlockBox pictureIn(Line line) {
        return line.fragments().stream().filter(Fragment.Box.class::isInstance).map(part -> ((Fragment.Box) part).box())
                .findFirst().orElseThrow();
    }

    private Line firstLine(String page) {
        return body(page).firstLine();
    }

    private BlockBox body(String page) {
        BlockBox root = BlockLayout.layOut(HtmlParser.parse("<body style='margin: 0'>" + page),
                PageFiles.nextTo(folder.resolve("page.html")), 800);
        return (BlockBox) root.contents().get(0);
    }
}
