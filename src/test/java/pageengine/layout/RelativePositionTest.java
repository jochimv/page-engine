package pageengine.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;

class RelativePositionTest {

    @Test
    void movesABoxWithoutMovingTheNextOne() {
        List<Content> boxes = body("<p style='position:relative;top:5px;left:7px'>a</p><p>b</p>").contents();
        BlockBox first = (BlockBox) boxes.get(0);
        assertEquals(7, first.x());
        assertEquals(5, first.y());
        assertEquals(5, first.firstLine().y());
        assertEquals(first.height(), ((BlockBox) boxes.get(1)).y());
    }

    @Test
    void topAndLeftWinOverBottomAndRight() {
        assertOffset(3, 4, "left:3px;right:9px;top:4px;bottom:9px");
        assertOffset(-3, -4, "right:3px;bottom:4px");
        assertOffset(0, 0, "");
    }

    @Test
    void percentagesReferToTheBoxAround() {
        assertOffset(400, 0, "left:50%;top:50%");
        BlockBox outer = (BlockBox) body("<div style='height:60px'><p style='position:relative;bottom:50%'></div>").contents().get(0);
        assertEquals(-30, ((BlockBox) outer.contents().get(0)).y());
    }

    @Test
    void withoutThePropertyPositionNothingMoves() {
        assertEquals(0, ((BlockBox) body("<p style='top:5px;left:7px'>a").contents().get(0)).x());
    }

    @Test
    void movesNestedBoxesTogether() {
        BlockBox outer = (BlockBox) body("<div style='position:relative;left:5px'><p style='position:relative;left:6px'>a").contents().get(0);
        assertEquals(11, ((BlockBox) outer.contents().get(0)).x());
    }

    @Test
    void movesInlineElementsWithEverythingInThem() {
        Line line = body("<p>a<b style='position:relative;top:5px;left:9px'>b<i style='position:relative;top:1px'>c</i></b>d")
                .firstLine();
        List<Fragment.Text> texts = line.fragments().stream().filter(Fragment.Text.class::isInstance)
                .map(Fragment.Text.class::cast).toList();
        double baseline = line.baseline();
        assertEquals(List.of(baseline, baseline + 5, baseline + 6, baseline), texts.stream().map(Fragment.Text::baseline).toList());
        assertEquals(texts.get(0).x() + texts.get(0).width() + 9, texts.get(1).x(), 0.001);
    }

    @Test
    void movesBlocksInsideOfInlineElements() {
        BlockBox block = (BlockBox) body("<b style='position:relative;left:9px'><i style='position:relative;top:1px'>"
                + "<p style='position:relative;left:1px'>a</p></i></b>").contents().get(1);
        assertEquals(10, block.x());
        assertEquals(1, block.y());
    }

    @Test
    void movesBoxesInLines() {
        Line line = body("<p><span style='display:inline-block;height:9px;position:relative;top:5px;left:2px'></span>").firstLine();
        BlockBox box = ((Fragment.Box) line.fragments().get(0)).box();
        assertEquals(2, box.x());
        assertEquals(line.baseline() + 5, box.y() + 9, 0.001);
    }

    private static void assertOffset(double x, double y, String style) {
        BlockBox box = (BlockBox) body("<p style='position:relative;" + style + "'>a").contents().get(0);
        assertEquals(x, box.x(), style);
        assertEquals(y, box.y(), style);
    }

    private static BlockBox body(String page) {
        BlockBox root = BlockLayout.layOut(HtmlParser.parse("<style>* { margin: 0 }</style>" + page), PageFiles.NONE, 800);
        return (BlockBox) root.contents().get(0);
    }
}
