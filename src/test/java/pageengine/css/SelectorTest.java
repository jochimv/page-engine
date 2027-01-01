package pageengine.css;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        for (String selector : List.of("", "p,", "p:hover", "p::first-line", "p::before b", "p:before.x", "p:not(::before)", "p::", "p[", "p[1]", "p[a", "p[a=]", "p[a=1]",
                "p[a==b]", "p[a!=b]", "p[a=b c]", "p +", "p + + p", "+ p", "p:not()", "p:not(a b)", "p:not(a", "p:not(:x)",
                "p:nth-child()", "p:nth-child(x)", "p:nth-child(1.5)", "p:nth-child(n+)", "p:nth-child(1 of p)", "> p", "p >", "p > > b",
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
        assertTrue(specificity("p ".repeat(64)) < specificity(".x"));
        assertEquals(specificity(".x"), specificity("[a]"));
        assertEquals(specificity("p.x"), specificity("p:nth-child(2)"));
        assertEquals(specificity("p#a"), specificity("p:not(b, .x, #a)"));
    }

    @Test
    void readsPseudoElements() {
        for (String selector : List.of("p::before", "p:BEFORE", "div > p::before ")) {
            assertEquals(PseudoElement.BEFORE, parse(selector).get(0).pseudoElement(), selector);
        }
        assertEquals(PseudoElement.AFTER, parse("div ::after").get(0).pseudoElement());
        assertEquals(null, parse("p").get(0).pseudoElement());
        assertEquals(specificity("div p"), specificity("p::before"));
    }

    @Test
    void matchesSiblings() {
        assertMatches("p + div", "d");
        assertMatches("div + p");
        assertMatches("p ~ div > p", "e");
        String list = "<i id=a class=x></i>text<b id=b></b><i id=c></i><b id=d></b><b id=e></b>";
        assertMatchesIn(list, "i + b", "b", "d");
        assertMatchesIn(list, ".x ~ b", "b", "d", "e");
        assertMatchesIn(list, "i ~ b + b", "e");
        assertMatchesIn(list, "b+i~b", "d", "e");
    }

    @Test
    void matchesPositions() {
        String list = "text<b id=a></b><b id=b></b><b id=c></b><b id=d></b><b id=e></b>text";
        assertMatchesIn(list, "b:first-child", "a");
        assertMatchesIn(list, "b:last-child", "e");
        assertMatchesIn(list, "b:nth-child(2)", "b");
        assertMatchesIn(list, "b:nth-child(odd)", "a", "c", "e");
        assertMatchesIn(list, "b:nth-child( EVEN )", "b", "d");
        assertMatchesIn(list, "b:nth-child(3n + 1)", "a", "d");
        assertMatchesIn(list, "b:nth-child(3n-1)", "b", "e");
        assertMatchesIn(list, "b:nth-child(-n+2)", "a", "b");
        assertMatchesIn(list, "b:nth-child(n + 4)", "d", "e");
        assertMatchesIn(list, "b:nth-child(-2n - 1)");
        assertMatchesIn(list, "b:nth-child(0n+3)", "c");
        assertMatchesIn("<html id=h><body id=b>", ":root", "h");
    }

    @Test
    void matchesAttributes() {
        String list = "<i id=a title='One two'></i><i id=b title=one-two></i><i id=c title=''></i><i id=d></i>";
        assertMatchesIn(list, "[title]", "a", "b", "c");
        assertMatchesIn(list, "i[ TITLE = 'One two' ]", "a");
        assertMatchesIn(list, "[title=one-two]", "b");
        assertMatchesIn(list, "[title~=two]", "a");
        assertMatchesIn(list, "[title|=one]", "b");
        assertMatchesIn(list, "[title^=one]", "b");
        assertMatchesIn(list, "[title^=one i]", "a", "b");
        assertMatchesIn(list, "[title$=two]", "a", "b");
        assertMatchesIn(list, "[title*='e t']", "a");
        assertMatchesIn(list, "[title*=''], [title^=''], [title$=''], [title~='']");
    }

    @Test
    void matchesWhatIsNotExcluded() {
        assertMatches("p:not(.x)", "e");
        assertMatches("*:not(p):not(b):not(html, head, body)", "a", "d");
    }

    @Test
    void matchesManySiblingsQuickly() {
        Element html = HtmlParser.parse("<b></b>".repeat(20_000));
        List<Selector> selectors = parse("i ~ b, i + b, b ~ b ~ i ~ b, b:not(b:first-child) + b:nth-child(2n) ~ i");
        assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> assertEquals(List.of(), matching(selectors, html, new ArrayList<>())));
    }

    @Test
    void matchesLongSelectorsInDeepPagesQuickly() {
        Element html = HtmlParser.parse("<div>".repeat(400));
        List<Selector> selectors = parse("b " + "div ".repeat(50) + "div > div");
        assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> assertEquals(List.of(), matching(selectors, html, new ArrayList<>())));
    }

    private static void assertMatches(String selector, String... ids) {
        assertMatchesIn(PAGE, selector, ids);
    }

    private static void assertMatchesIn(String page, String selector, String... ids) {
        List<Selector> selectors = parse(selector);
        assertFalse(selectors.isEmpty(), selector);
        assertEquals(List.of(ids), matching(selectors, HtmlParser.parse(page), new ArrayList<>()), selector);
    }

    private static List<String> matching(List<Selector> selectors, Element html, List<String> ids) {
        return matchingInside(selectors.stream().map(SelectorMatcher::new).toList(), html, ids);
    }

    private static List<String> matchingInside(List<SelectorMatcher> selectors, Element element, List<String> ids) {
        if (selectors.stream().anyMatch(selector -> selector.matches(element)) && element.id() != null) {
            ids.add(element.id());
        }
        for (Node child : element.children()) {
            if (child instanceof Element childElement) {
                matchingInside(selectors, childElement, ids);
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
