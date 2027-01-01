package pageengine.css;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import pageengine.html.PageFiles;

/** Every style sheet here sets widths; the tests look at which of them are left. */
class CssParserTest {

    @Test
    void readsRules() {
        assertWidths("p { width: 1px; height: 2px } div, b {width:2px}", 1, 2);
        assertEquals(2, new CssParser(PageFiles.NONE, 800).parseStyleSheet("div, b {}").get(0).selectors().size());
    }

    @Test
    void skipsRulesWithUnknownSelectors() {
        assertWidths("p:hover { width: 1px } p, a[x!='}'] { width: 2px } p { width: 3px }", 3);
    }

    @Test
    void skipsAtRules() {
        assertWidths("@charset 'x'; @media print { p { width: 1px } } @x (;) y; p { width: 2px }", 2);
    }

    @Test
    void skipsBrokenDeclarationsOnly() {
        assertWidths("p { width; width: 1px; :2px; width 3px; $width: 4px; width: 5px }", 1, 5);
        assertWidths("p { color: {; width: 1px }; width: 2px }", 2);
        assertWidths("p { x: (; width: 1px; ); width: 2px }", 2);
        assertWidths("p { font: 'a\n; width: 1px }", 1);
        assertWidths("p { b { width: 1px } width: 2px }", 2);
        assertEquals(List.of(), CssParser.parseStyleAttribute("width: 1px }"));
        assertWidths("p { width: 1px {} ; width: 2px }", 2);
    }

    @Test
    void closesWhatIsOpenAtTheEnd() {
        assertWidths("p { width: 1px", 1);
        assertWidths("p { color: rgb(1,2,3");
        assertEquals(1, new CssParser(PageFiles.NONE, 800).parseStyleSheet("p { color: rgb(1,2,3").get(0).declarations().size());
        assertWidths("p { width: 1px } b", 1);
    }

    @Test
    void ignoresHtmlCommentSigns() {
        assertWidths("<!-- p { width: 1px } -->", 1);
    }

    @Test
    void readsStyleAttributes() {
        assertEquals(List.of(new Declaration.Known(Property.WIDTH, new Value.Length(2, Unit.PX), false)),
                CssParser.parseStyleAttribute(" ;color:}; width : 2px ;"));
    }

    private static void assertWidths(String source, Integer... expected) {
        List<Integer> widths = new ArrayList<>();
        for (Rule rule : new CssParser(PageFiles.NONE, 800).parseStyleSheet(source)) {
            for (Declaration declaration : rule.declarations()) {
                if (declaration instanceof Declaration.Known(Property property, Value value, boolean important)
                        && property == Property.WIDTH) {
                    widths.add((int) ((Value.Length) value).amount());
                }
            }
        }
        assertEquals(List.of(expected), widths, source);
    }
}
