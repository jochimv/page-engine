package pageengine.html;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HtmlParserTest {

    @Test
    void addsTheMissingElementsAroundThePage() {
        assertEquals("<html><head></head><body></body></html>", tree(""));
        assertEquals("<html><head><title>t</title></head><body>a</body></html>", tree(" <title>t</title> a"));
    }

    @Test
    void keepsTheStructureOfACompletePage() {
        assertEquals("<html><head><style>p{}</style></head><body>\n<p>a</p>\n\n</body></html>",
                tree("<!DOCTYPE html>\n<html>\n<head>\n<style>p{}</style>\n</head>\n<body>\n<p>a</p>\n</body>\n</html>"));
    }

    @Test
    void mergesTheAttributesOfLateHtmlAndBodyTags() {
        Element html = HtmlParser.parse("<p>a<html id=h><body id=b class='x y'><body id=c>");
        Element body = (Element) html.children().get(1);
        assertEquals("h", html.id());
        assertEquals("b", body.id());
        assertEquals(java.util.Set.of("x", "y"), body.classes());
    }

    @Test
    void closesParagraphsBeforeBlocks() {
        assertBody("<p>a</p><p>b</p><div>c</div>", "<p>a<p>b<div>c</div>");
        assertBody("<p>a<b>b</b></p><h1>c</h1>", "<p>a<b>b<h1>c</h1>");
    }

    @Test
    void closesListItems() {
        assertBody("<ul><li>a</li><li>b<ul><li>c</li></ul></li><li>d</li></ul>",
                "<ul><li>a<li>b<ul><li>c</ul><li>d</ul>");
        assertBody("<dl><dt>a</dt><dd>b</dd><dt>c</dt></dl>", "<dl><dt>a<dd>b<dt>c</dl>");
        assertBody("<ul><li>a<ul>b</ul></li></ul>", "<ul><li>a<ul></li>b</ul></ul>");
    }

    @Test
    void closesTableCellsAndRows() {
        assertBody("<table><tr><td>a</td><td>b</td></tr><tr><td>c</td></tr></table>d",
                "<table><tr><td>a<td>b<tr><td>c</table>d");
    }

    @Test
    void closesHeadingsAndOptions() {
        assertBody("<h1>a</h1><h2>b</h2>", "<h1>a<h2>b</h2>");
        assertBody("<h1>a<i>b<h2>c</h2></i></h1>", "<h1>a<i>b<h2>c</h2>");
        assertBody("<select><option>a</option><option>b</option></select>", "<select><option>a<option>b</select>");
        assertBody("<table><thead></thead><tbody><tr></tr></tbody></table>", "<table><thead><tbody><tr></table>");
    }

    @Test
    void doesNotPutContentIntoVoidElements() {
        assertBody("a<br></br>b<hr></hr>c", "a<br>b<hr/>c");
    }

    @Test
    void ignoresWrongEndTags() {
        assertBody("<div>a<p></p>b</div>c", "<div>a</span></p>b</div></div>c");
        assertBody("<b>a<div>bc</div></b>", "<b>a<div>b</b>c</div>");
        assertBody("<h1>a</h1>b", "<h1>a</h2>b");
        assertBody("a<br></br>b", "a</br>b");
        assertBody("<table><tr><td><p>a</p></td></tr></table>", "<table><tr><td></table><p>a".replace("</table>", "</div>"));
    }

    @Test
    void keepsReadingAfterTheEndOfTheBody() {
        assertBody("a<p>b</p>", "a</body></html><p>b");
    }

    @Test
    void limitsTheDepthOfTheTree() {
        Element element = HtmlParser.parse("<div>".repeat(5000) + "x");
        int depth = 1;
        while (element.children().get(element.children().size() - 1) instanceof Element child) {
            element = child;
            depth++;
        }
        assertTrue(depth <= HtmlParser.MAX_DEPTH, "depth " + depth);
        assertEquals("x", element.textContent());
    }

    private static void assertBody(String expected, String source) {
        assertEquals("<html><head></head><body>" + expected + "</body></html>", tree(source));
    }

    private static String tree(String source) {
        return write(HtmlParser.parse(source));
    }

    private static String write(Node node) {
        if (node instanceof Element element) {
            StringBuilder text = new StringBuilder("<" + element.name() + ">");
            element.children().forEach(child -> text.append(write(child)));
            return text.append("</").append(element.name()).append(">").toString();
        }
        return ((Text) node).content();
    }
}
