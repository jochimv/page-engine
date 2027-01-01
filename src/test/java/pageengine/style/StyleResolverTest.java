package pageengine.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import pageengine.css.PseudoElement;
import pageengine.font.FontFace;
import pageengine.html.Element;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;
import pageengine.html.Node;

class StyleResolverTest {

    @Test
    void laterRulesWinOverEarlierOnes() {
        assertEquals(0x0000ff, style("p { color: red } p { color: blue }", "<p id=x>").color());
    }

    @Test
    void specificityWinsOverOrder() {
        assertEquals(0xff0000, style("#x { color: red } .a { color: blue } p { color: lime }", "<p id=x class=a>").color());
        assertEquals(0xff0000, style("p, #x { color: red } .a { color: blue }", "<p id=x class=a>").color());
    }

    @Test
    void theStyleAttributeWinsOverRulesAndImportantOverBoth() {
        String page = "<p id=x style='color: lime; width: 1px !important'>";
        assertEquals(0x00ff00, style("#x { color: red }", page).color());
        assertEquals(0xff0000, style("p { color: red !important }", page).color());
        assertEquals(new Size.Px(1), style("p { width: 2px !important }", page).dimensions().width());
    }

    @Test
    void rulesOfThePageWinOverDefaultRules() {
        assertEquals(new Size.Px(0), style("* { margin: 0 }", "<p id=x>").margin().top());
        assertEquals(new Size.Px(16), style("", "<p id=x>").margin().top());
        assertEquals(Style.Display.NONE, style("", "<title id=x>").display());
    }

    @Test
    void linksAndQuotesHaveDefaultStyles() {
        assertEquals(0x0000ee, style("", "<a href=x id=x>").color());
        assertEquals(0, style("", "<a id=x>").color());
        assertEquals(0xff0000, style("a:link { color: red }", "<a href=x id=x>").color());
        assertEquals(0, style("a:link { color: red }", "<a id=x>").color());
        assertEquals(Style.Display.NONE, style("", "<p hidden id=x>").display());
        Element quote = (Element) HtmlParser.parse("<body><q>").childElements().get(1).children().get(0);
        StyleResolver resolver = new StyleResolver(quote, PageFiles.NONE, new Viewport(800, 600));
        assertEquals("“", resolver.resolve(quote, PseudoElement.BEFORE, resolver.resolve(quote, null)).content());
    }

    @Test
    void inheritsTextPropertiesOnly() {
        Style style = style("div { color: red; width: 5px; text-align: right; background-color: blue }", "<div><p id=x>");
        assertEquals(0xff0000, style.color());
        assertEquals(TextStyle.Align.RIGHT, style.text().align());
        assertEquals(Size.AUTO, style.dimensions().width());
        assertNull(style.backgroundColor());
    }

    @Test
    void inheritAndInitialCanBeAskedFor() {
        Style style = style("div { width: 5px; color: red; border: 2px solid lime } p { width: inherit; color: initial; "
                + "border: inherit }", "<div><p id=x>");
        assertEquals(new Size.Px(5), style.dimensions().width());
        assertEquals(0, style.color());
        assertEquals(new Border(2, Border.Line.SOLID, 0x00ff00), style.border().left());
    }

    @Test
    void computesEmFromTheRightFontSize() {
        Style style = style("div { font-size: 20px } p { font-size: 2em; width: 2em }", "<div><p id=x>");
        assertEquals(40, style.fontSize());
        assertEquals(new Size.Px(80), style.dimensions().width());
    }

    @Test
    void computesUnitsOfTheRootAndTheWindow() {
        Style style = style("html { font-size: 2rem } p { font-size: 10px; width: 2rem; min-width: 10vw; height: 10vh }",
                "<p id=x>");
        assertEquals(new Size.Px(64), style.dimensions().width());
        assertEquals(new Size.Px(40), style.dimensions().minWidth());
        assertEquals(new Size.Px(60), style.dimensions().height());
        assertEquals(new Size.Px(96), style("html { font-size: 2rem; width: 3rem }", "<html id=x>").dimensions().width());
        assertEquals(48, fontSize("3rem"));
        assertEquals(20, fontSize("5vw"));
    }

    @Test
    void computesFontSizes() {
        assertEquals(10, fontSize("50%"));
        assertEquals(24, fontSize("larger"));
        assertEquals(13, fontSize("small"));
        assertEquals(20 / 1.2, fontSize("smaller"));
        assertEquals(16, fontSize("initial"));
        assertEquals(10_000, fontSize("99999999em"));
    }

    @Test
    void computesFontWeightAndStyle() {
        assertEquals(900, style("div { font-weight: bold }", "<div><b id=x>").fontWeight());
        assertEquals(400, style("div { font-weight: bold } p { font-weight: lighter }", "<div><p id=x>").fontWeight());
        int[][] steps = {{100, 400, 100}, {300, 400, 100}, {400, 700, 100}, {500, 700, 100}, {600, 900, 400},
                {700, 900, 400}, {800, 900, 700}, {950, 950, 700}};
        for (int[] step : steps) {
            String css = "div { font-weight: " + step[0] + " } p { font-weight: ";
            assertEquals(step[1], style(css + "bolder }", "<div><p id=x>").fontWeight(), "bolder than " + step[0]);
            assertEquals(step[2], style(css + "lighter }", "<div><p id=x>").fontWeight(), "lighter than " + step[0]);
        }
        assertTrue(style("", "<h1 id=x>").font().face() == FontFace.of(true, false));
        assertFalse(style("p { font-weight: 500 }", "<p id=x>").font().face() == FontFace.of(true, false));
        assertTrue(style("", "<em><p id=x>").italic());
        assertFalse(style("p { font-style: normal }", "<em><p id=x>").italic());
    }

    @Test
    void inheritsLineHeightAsNumberOrAsPixels() {
        assertEquals(new LineHeight.Factor(1.5), style("div { line-height: 1.5 }", "<div><p id=x>").lineHeight());
        assertEquals(new LineHeight.Px(32), style("div { line-height: 2em } p { font-size: 50px }", "<div><p id=x>").lineHeight());
        assertEquals(new LineHeight.Px(24), style("p { line-height: 150% }", "<p id=x>").lineHeight());
    }

    @Test
    void computesBorders() {
        assertEquals(new Border(3, Border.Line.SOLID, 0xff0000), border("color: red; border: solid"));
        assertEquals(new Border(1, Border.Line.DASHED, 0), border("border: 0.3px dashed"));
        assertEquals(new Border(2, Border.Line.SOLID, 0), border("border: 2.9px solid"));
        assertEquals(new Border(1, Border.Line.SOLID, 0), border("border: 1px solid"));
        assertEquals(new Border(0, Border.Line.SOLID, 0), border("border: 0 solid"));
        assertEquals(new Border(0, Border.Line.HIDDEN, 0), border("border: 3px hidden"));
        assertEquals(new Border(0, Border.Line.NONE, 0x0000ff), border("border: 5px blue"));
        assertEquals(new Border(5, Border.Line.SOLID, null), border("border: thick solid transparent"));
    }

    @Test
    void replacesVariables() {
        assertEquals(0xff0000, color("--c: red", "color: var(--c)"));
        assertEquals(0x0000ff, color("--c: red", "--c: blue; color: var( --c )"));
        assertEquals(0x0000ff, color("--a: red", "--a: inherit; --b: blue; --c: var(--b); color: var(--c)"));
        assertEquals(0xff0000, color("--C: blue", "color: var(--c, red)"));
        assertEquals(0xff0000, color("", "color: var(--a, var(--b, red))"));
        assertEquals(0x010203, color("--n: 1, 2", "color: rgb(var(--n), 3)"));
        assertEquals(0xff0000, color("--c: red !important; --c: blue", "color: blue; color: var(--c) !important"));
        Style style = style("p { --w: 1px; margin: var(--w) 2px; border: var(--w) solid }", "<p id=x>");
        assertEquals(new Size.Px(1), style.margin().top());
        assertEquals(new Size.Px(2), style.margin().left());
        assertEquals(1, style.border().left().width());
    }

    @Test
    void ignoresDeclarationsWhoseVariablesHaveNoValue() {
        // The color is inherited then, and does not come from the declaration before.
        assertEquals(0x00ff00, color("color: lime", "color: red; color: var(--c)"));
        assertEquals(0x00ff00, color("color: lime", "--c: 5px; color: red; color: var(--c)"));
        assertEquals(0x00ff00, color("color: lime", "--a: var(--b); --b: var(--a); color: var(--a)"));
        assertEquals(0x00ff00, color("color: lime; --c: red", "--c: initial; color: var(--c)"));
        assertEquals(new Size.Px(0), style("p { margin: var(--c) }", "<p id=x>").margin().top());
        assertEquals(new Size.Px(16), style("p { no(margin: var(--c) }", "<p id=x>").margin().top());
    }

    @Test
    void limitsTheSizeOfVariables() {
        StringBuilder css = new StringBuilder("p { --v0: a a a a a a a a a a;");
        StringBuilder chain = new StringBuilder("p { --c0: red;");
        for (int i = 1; i < 30; i++) {
            css.append("--v%d: var(--v%d) var(--v%d);".formatted(i, i - 1, i - 1));
        }
        for (int i = 1; i < 20_000; i++) {
            chain.append("--c%d: var(--c%d);".formatted(i, i - 1));
        }
        assertEquals(0, style(css + "color: var(--v29) }", "<p id=x>").color());
        assertEquals(0, style(chain + "color: var(--c19999, black) }", "<p id=x>").color());
    }

    @Test
    void keepsCalculatedSizesAboveZero() {
        Style style = style("p { width: calc(1px - 2px); margin-top: calc(1px - 2px); padding-top: calc(10% - 5px); "
                + "font-size: calc(1em - 50% + 1px) }", "<p id=x>");
        assertEquals(new Size.Px(0), style.dimensions().width());
        assertEquals(new Size.Px(-1), style.margin().top());
        assertEquals(5, style.padding().top().toPx(100));
        assertEquals(0, style.padding().top().toPx(40));
        assertEquals(9, style.fontSize());
    }

    private static int color(String parent, String element) {
        return style("div { " + parent + " } p { " + element + " }", "<div><p id=x>").color();
    }

    private static double fontSize(String value) {
        return style("div { font-size: 20px } p { font-size: " + value + " }", "<div><p id=x>").fontSize();
    }

    private static Border border(String declarations) {
        return style("p { " + declarations + " }", "<p id=x>").border().top();
    }

    /** The style of the element with the id "x". */
    private static Style style(String css, String page) {
        Element html = HtmlParser.parse("<style>" + css + "</style>" + page);
        return find(new StyleResolver(html, PageFiles.NONE, new Viewport(400, 600)), html, null);
    }

    private static Style find(StyleResolver resolver, Element element, Style parent) {
        Style style = resolver.resolve(element, parent);
        if ("x".equals(element.id())) {
            return style;
        }
        for (Node child : element.children()) {
            Style found = child instanceof Element childElement ? find(resolver, childElement, style) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
