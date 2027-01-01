package pageengine.css;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import pageengine.html.Element;
import pageengine.html.HtmlParser;
import pageengine.html.Node;

class SelectorTest {

    private static final String PAGE =
            "<div id=a class='x y'><p id=b class=x><b id=c></b></p><div id=d><p id=e class='y'></p></div></div>";

    @Test
    void matchesByNameClassAndId() {
        assertMatches("p", "b", "e");
        assertMatches("P", "b", "e");
        assertMatches(".x", "a", "b");
        assertMatches(".X");
        assertMatches("#c", "c");
        assertMatches("*", "a", "b", "c", "d", "e");
        assertMatches("p.x#b", "b");
        assertMatches(".x.y", "a");
        assertMatches("#b#c");
    }

    @Test
    void matchesDescendantsAndChildren() {
        assertMatches("div p", "b", "e");
        assertMatches("#a > p", "b");
        assertMatches("#a>div>p", "e");
        assertMatches("div div p", "e");
        assertMatches("div div div p");
        assertMatches(".x > .x b", "c");
        assertMatches("html > body > div", "a");
        assertMatches("p p");
    }

    @Test
    void matchesAnyOfSeveralSelectors() {
        assertMatches("b , #d,.none", "c", "d");
    }

    @Test
    void doesNotAcceptUnknownSelectors() {
        for (String selector : List.of("", "p,", "p:hover", "p::before", "p[a]", "p + p", "p ~ p", "> p", "p >", "p > > b",
                "#1", ". x", "p..x", "p, b:hover", "p*", "p/b")) {
            assertEquals(List.of(), parse(selector), selector);
        }
    }

    @Test
    void computesSpecificity() {
        List<String> ordered = List.of("*", "p", "div p", ".x", "p.x", ".x.y", "#a", "#a p", "#a .x", "#a#b");
        for (int i = 1; i < ordered.size(); i++) {
            assertTrue(specificity(ordered.get(i - 1)) < specificity(ordered.get(i)), ordered.get(i));
        }
        assertEquals(specificity("div > p"), specificity("div p"));
        assertTrue(specificity("p ".repeat(5000)) < specificity(".x"));
    }

    @Test
    void matchesLongSelectorsInDeepPagesQuickly() {
        Element html = HtmlParser.parse("<div>".repeat(400));
        List<Selector> selectors = parse("b " + "div ".repeat(50) + "div > div");
        assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> assertEquals(List.of(), matching(selectors, html, new ArrayList<>())));
    }

    private static void assertMatches(String selector, String... ids) {
        assertEquals(List.of(ids), matching(parse(selector), HtmlParser.parse(PAGE), new ArrayList<>()), selector);
    }

    private static List<String> matching(List<Selector> selectors, Element element, List<String> ids) {
        if (selectors.stream().anyMatch(selector -> selector.matches(element)) && element.id() != null) {
            ids.add(element.id());
        }
        for (Node child : element.children()) {
            if (child instanceof Element childElement) {
                matching(selectors, childElement, ids);
            }
        }
        return ids;
    }

    private static int specificity(String selector) {
        return parse(selector).get(0).specificity();
    }

    private static List<Selector> parse(String selectors) {
        return SelectorParser.parse(CssTokenizer.tokenize(selectors));
    }
}
