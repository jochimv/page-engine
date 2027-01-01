package pageengine.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.StringJoiner;
import org.junit.jupiter.api.Test;
import pageengine.html.HtmlParser;

/** The boxes are written as "x,y widthxheight" for every element with an id, in a window that is 400 pixels wide. */
class BlockLayoutTest {

    @Test
    void stacksBlocks() {
        assertBoxes("a 0,0 400x30, b 0,30 400x20", "<div id=a style='height:30px'></div><div id=b style='height:20px'></div>");
    }

    @Test
    void addsMarginBorderAndPaddingToTheContent() {
        assertBoxes("a 5,5 390x46, b 18,18 364x20",
                "<div id=a style='margin:5px;border:3px solid;padding:10px'><div id=b style='height:20px'></div></div>");
    }

    @Test
    void addsEveryEdgeOnItsOwnSide() {
        assertBoxes("a 4,1 394x30, b 23,10 361x10", "<div id=a style='border:solid;border-width:2px 3px 4px 5px;"
                + "margin:1px 2px 3px 4px;padding:7px 11px 7px 14px'><div id=b style='height:10px'></div></div>");
    }

    @Test
    void usesTheGivenWidth() {
        assertBoxes("a 0,0 120x0, b 10,0 50x0",
                "<div id=a style='width:100px;padding:0 10px'><div id=b style='width:50%'></div></div>");
    }

    @Test
    void centersWithAutoMargins() {
        assertBoxes("a 150,0 100x0", "<div id=a style='width:100px;margin:auto'></div>");
        assertBoxes("a 290,0 100x0", "<div id=a style='width:100px;margin-left:auto;margin-right:10px'></div>");
        assertBoxes("a 0,0 500x0", "<div id=a style='width:500px;margin:auto'></div>");
    }

    @Test
    void neverGetsANegativeWidth() {
        assertBoxes("a 300,0 20x0", "<div id=a style='margin:0 300px;padding:0 10px'></div>");
    }

    @Test
    void resolvesPercentagesOfTheWidth() {
        assertBoxes("a 40,40 320x80", "<div id=a style='margin:10%;padding:10%'></div>");
    }

    @Test
    void resolvesPercentageHeightsOnlyIfTheHeightIsKnown() {
        assertBoxes("a 0,0 400x200, b 0,0 400x50",
                "<div id=a style='height:200px'><div id=b style='height:25%'></div></div>");
        assertBoxes("a 0,0 400x0, b 0,0 400x0", "<div id=a><div id=b style='height:25%'></div></div>");
        assertBoxes("h 0,0 400x600, a 0,0 400x300",
                "<html id=h style='height:100%'><body style='height:100%'><div id=a style='height:50%'></div>");
    }

    @Test
    void keepsTheWidthBetweenMinimumAndMaximum() {
        assertBoxes("a 100,0 200x0", "<div id=a style='max-width:50%;margin:0 auto'></div>");
        assertBoxes("a 0,0 300x0", "<div id=a style='width:100px;max-width:200px;min-width:300px'></div>");
        assertBoxes("a 0,0 500x0", "<div id=a style='min-width:500px;margin:auto'></div>");
        assertBoxes("a 0,0 210x0", "<div id=a style='max-width:200px;padding:0 5px'></div>");
    }

    @Test
    void keepsTheHeightBetweenMinimumAndMaximum() {
        String content = "<div id=b style='height:50px;margin-bottom:9px'></div></div><div id=c style='height:1px'></div>";
        assertBoxes("a 0,0 400x50, b 0,0 400x50, c 0,59 400x1", "<div id=a style='min-height:40px'>" + content);
        assertBoxes("a 0,0 400x80, b 0,0 400x50, c 0,80 400x1", "<div id=a style='min-height:80px'>" + content);
        assertBoxes("a 0,0 400x30, b 0,0 400x50, c 0,30 400x1", "<div id=a style='max-height:30px'>" + content);
        assertBoxes("a 0,0 400x20, b 0,0 400x10",
                "<div id=a style='height:90px;max-height:20px'><div id=b style='height:50%'></div></div>");
        assertBoxes("a 0,20 400x5", "<div style='margin:20px 0;'></div><div id=a style='min-height:5px'></div>");
        assertBoxes("a 0,0 400x0", "<div id=a style='min-height:50%'></div>");
    }

    @Test
    void canCountPaddingAndBorderAsPartOfTheSize() {
        String style = "<div id=a style='box-sizing:border-box;border:1px solid;padding:4px;";
        assertBoxes("a 0,0 100x50, b 5,5 90x20",
                style + "width:100px;height:50px'><div id=b style='height:50%'></div></div>");
        assertBoxes("a 0,0 10x10", style + "width:2px;height:2px'></div>");
        assertBoxes("a 0,0 200x30", style + "max-width:50%;min-height:30px'></div>");
    }

    @Test
    void collapsesMarginsOfNeighbours() {
        String page = "<div style='height:10px;margin-bottom:%s'></div><div id=a style='height:10px;margin-top:%s'></div>";
        assertBoxes("a 0,30 400x10", page.formatted("20px", "15px"));
        assertBoxes("a 0,25 400x10", page.formatted("20px", "-5px"));
        assertBoxes("a 0,0 400x10", page.formatted("-5px", "-10px"));
    }

    @Test
    void collapsesMarginsOfParentAndFirstChild() {
        assertBoxes("a 0,20 400x10, b 0,20 400x10",
                "<div id=a style='margin-top:10px'><div id=b style='height:10px;margin-top:20px'></div></div>");
        assertBoxes("a 0,10 400x31, b 0,31 400x10", "<div id=a style='margin-top:10px;padding-top:1px'>"
                + "<div id=b style='height:10px;margin-top:20px'></div></div>");
    }

    @Test
    void collapsesMarginsOfParentAndLastChild() {
        String page = "<div id=a style='margin-bottom:10px;%s'><div style='height:10px;margin-bottom:20px'></div></div>"
                + "<div id=b style='height:5px'></div>";
        assertBoxes("a 0,0 400x10, b 0,30 400x5", page.formatted(""));
        assertBoxes("a 0,0 400x31, b 0,41 400x5", page.formatted("border-bottom:1px solid"));
        assertBoxes("a 0,0 400x50, b 0,60 400x5", page.formatted("height:50px"));
    }

    @Test
    void collapsesMarginsThroughEmptyBlocks() {
        assertBoxes("a 0,30 400x0, b 0,35 400x5", "<div style='height:10px;margin-bottom:10px'></div>"
                + "<div id=a style='margin:20px 0 25px'></div><div id=b style='height:5px;margin-top:5px'></div>");
        assertBoxes("a 0,20 400x5, b 0,20 400x0, c 0,20 400x5", "<div id=a><div id=b style='margin:10px 0'></div>"
                + "<div id=c style='height:5px;margin-top:20px'></div></div>");
    }

    @Test
    void neverGetsANegativeHeight() {
        assertBoxes("a 0,0 400x1, b 0,-19 400x10, c 0,1 400x5", "<div id=a style='border-top:1px solid'>"
                + "<div id=b style='margin-top:-20px;height:10px'></div></div><div id=c style='height:5px'></div>");
    }

    @Test
    void doesNotCollapseTheMarginsOfTheRoot() {
        assertBoxes("h 5,5 390x40, b 15,15 370x20",
                "<html id=h style='margin:5px'><body id=b style='margin:10px'><div style='height:20px'></div>");
    }

    @Test
    void leavesOutWhatIsNotDisplayed() {
        assertBoxes("b 0,0 400x0", "<div id=a style='display:none'><div id=c></div></div><div id=b></div>");
        assertNull(BlockLayout.layOut(HtmlParser.parse("<html style='display:none'>a"), 400));
    }

    @Test
    void takesBlocksOutOfInlineElements() {
        assertBoxes("a 0,0 400x10, b 0,10 400x5",
                "<b><i><div id=a style='height:10px'></div></i><div id=b style='height:5px'></div></b>");
    }

    private static void assertBoxes(String expected, String page) {
        StringJoiner boxes = new StringJoiner(", ");
        write(BlockLayout.layOut(HtmlParser.parse("<style>body { margin: 0 }</style>" + page), 400), boxes);
        assertEquals(expected, boxes.toString(), page);
    }

    private static void write(BlockBox box, StringJoiner boxes) {
        if (box.element().id() != null) {
            boxes.add("%s %.0f,%.0f %.0fx%.0f".formatted(box.element().id(), box.x(), box.y(), box.width(), box.height()));
        }
        for (Content content : box.contents()) {
            if (content instanceof BlockBox child) {
                write(child, boxes);
            }
        }
    }
}
