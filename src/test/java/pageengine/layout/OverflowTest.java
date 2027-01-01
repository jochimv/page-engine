package pageengine.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;

class OverflowTest {

    @Test
    void marginsStayInsideOfBoxesThatHideOverflow() {
        BlockBox body = body("<div style='overflow:hidden;margin:5px 0'><p style='margin:20px 0;height:10px'></p></div>");
        BlockBox box = (BlockBox) body.contents().get(0);
        assertEquals(5, box.y());
        assertEquals(50, box.height());
    }

    @Test
    void marginsDoNotCollapseThroughEmptyBoxesThatHideOverflow() {
        assertEquals(30, body("<p style='margin:0;height:0'></p><div style='overflow:hidden;margin:10px 0 20px'></div>"
                + "<p style='margin:0;height:1px'></p>").contents().stream().map(BlockBox.class::cast).toList().get(2).y());
    }

    @Test
    void theBaselineOfABoxThatHidesOverflowIsItsLowerEdge() {
        String box = "<div style='display:inline-block;margin-bottom:3px;%s'>a</div>";
        Line line = body(box.formatted("overflow:hidden")).firstLine();
        BlockBox hiding = ((Fragment.Box) line.fragments().get(0)).box();
        assertEquals(line.baseline(), hiding.y() + hiding.height() + 3, 0.001);
        line = body("<div style='display:inline-block'>a<hr style='margin:0'><p style='height:30px;margin:0'></div>").firstLine();
        BlockBox outer = ((Fragment.Box) line.fragments().get(0)).box();
        assertEquals(line.baseline(), outer.y() + outer.height() - 30, 0.001);
    }

    private static BlockBox body(String page) {
        BlockBox root = BlockLayout.layOut(HtmlParser.parse("<body style='margin:0'>" + page), PageFiles.NONE, 800);
        return (BlockBox) root.contents().get(0);
    }
}
