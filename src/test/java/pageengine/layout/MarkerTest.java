package pageengine.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;
import pageengine.style.ListStyle;

class MarkerTest {

    @Test
    void countsTheItemsOfEveryList() {
        assertMarkers("<ol><li><li><ol><li></ol><li></ol><ol><li></ol>", "1.", "2.", "1.", "3.", "1.");
        assertMarkers("<ol start=5><li><li value=-1><li></ol>", "5.", "-1.", "0.");
        assertMarkers("<ol start=x><li><li value=99999999999><li style='display:none'><li></ol>", "1.", "2.", "3.");
    }

    @Test
    void writesNumbersInSeveralWays() {
        String page = "<ol start=%d style='list-style-type:%s'><li></ol>";
        assertMarkers(page.formatted(26, "lower-alpha"), "z.");
        assertMarkers(page.formatted(27, "upper-latin"), "AA.");
        assertMarkers(page.formatted(703, "lower-latin"), "aaa.");
        assertMarkers(page.formatted(0, "lower-alpha"), "0.");
        assertMarkers(page.formatted(1994, "lower-roman"), "mcmxciv.");
        assertMarkers(page.formatted(3999, "upper-roman"), "MMMCMXCIX.");
        assertMarkers(page.formatted(4000, "upper-roman"), "4000.");
    }

    @Test
    void usesOtherSignsInInnerLists() {
        assertMarkers("<ul><li><ul><li><ul><li></ul></ul></ul>", "DISC", "CIRCLE", "SQUARE");
        assertMarkers("<ol><li><ul><li></ul></ol>", "1.", "CIRCLE");
    }

    @Test
    void placesMarkersInFrontOfTheFirstLine() {
        // At this font size a digit is 11.39 pixels wide, and a dot and a space are 5.69.
        BlockBox item = items("<ol style='font-size:20.48px'><li><p>a</ol>").get(0);
        Fragment.Text marker = (Fragment.Text) item.marker();
        assertEquals(40 - 11.39 - 2 * 5.69, marker.x(), 0.01);
        assertEquals(item.firstLine().baseline(), marker.baseline());
    }

    @Test
    void itemsWithoutVisibleContentAreOneLineHigh() {
        List<BlockBox> items = items("<ul style='margin:16px 0;line-height:18px'><li><b></b><li><li>a</ul>");
        assertEquals(18, items.get(0).height());
        assertEquals(36, items.get(2).y() - items.get(0).y());
    }

    @Test
    void canPutMarkersIntoTheText() {
        BlockBox item = items("<ul style='list-style-position:inside;font-size:16px'><li>a</ul>").get(0);
        assertNull(item.marker());
        List<Fragment> fragments = item.firstLine().fragments();
        assertEquals(new Fragment.Symbol(ListStyle.Type.DISC, 0, 40, item.firstLine().baseline() - 7, 5), fragments.get(0));
        assertEquals(40 + 5 + 16 + 1, ((Fragment.Text) fragments.get(1)).x());
    }

    private static void assertMarkers(String page, String... expected) {
        List<String> markers = items(page).stream().map(item -> switch (item.marker()) {
            case Fragment.Text text -> text.text().strip();
            case Fragment.Symbol symbol -> symbol.type().name();
            default -> "";
        }).toList();
        assertEquals(List.of(expected), markers, page);
    }

    private static List<BlockBox> items(String page) {
        List<BlockBox> items = new ArrayList<>();
        collectItems(BlockLayout.layOut(HtmlParser.parse("<body style='margin:0'>" + page), PageFiles.NONE, 400), items);
        return items;
    }

    private static void collectItems(BlockBox box, List<BlockBox> items) {
        if (box.element().name().equals("li")) {
            items.add(box);
        }
        for (Content content : box.contents()) {
            if (content instanceof BlockBox child) {
                collectItems(child, items);
            }
        }
    }
}
