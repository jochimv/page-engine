package pageengine.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import pageengine.html.HtmlParser;

/**
 * At a font size of 20.48 pixels every unit of the font is a hundredth of a pixel: an "a" is 11.39 pixels wide, a space and a
 * "t" are 5.69. A line is 19 + 4 + 1 = 24 pixels high.
 */
class ParagraphLayoutTest {

    @Test
    void breaksLinesBetweenWords() {
        assertLines(60, "aa aa aa", "aa aa", "aa");
        assertLines(52, "aa aa", "aa aa");
        assertLines(51, "aa aa", "aa", "aa");
    }

    @Test
    void doesNotBreakLongWords() {
        assertLines(20, "t aaaaaaaa t", "t", "aaaaaaaa", "t");
    }

    @Test
    void treatsWhiteSpaceAsOneSpace() {
        assertLines(300, "\n a \n\t <b> a</b> <i> </i> a ", "a |a| |a");
    }

    @Test
    void breaksAfterHyphensInWords() {
        assertLines(30, "aa-aa", "aa-", "aa");
        assertLines(30, "aa-<b>aa</b>", "aa-", "aa");
        assertLines(20, "aa -11", "aa", "-11");
        assertLines(20, "aa&nbsp;aa", "aa\u00a0aa");
    }

    @Test
    void breaksAtSignsBetweenWords() {
        assertLines(0, "a?a a?\" a?!", "a?", "a", "a?\"", "a?!");
        assertLines(0, "a\u2014a a\u2013a \u2013a", "a", "\u2014", "a", "a\u2013", "a", "\u2013a");
        assertLines(0, "a\u2026a a\u2026)", "a\u2026", "a", "a\u2026)");
        assertLines(0, "a(a) a)(a", "a(a)", "a)", "(a");
        assertLines(0, "a\u200ba a/a a.a 1,1", "a\u200b", "a", "a/a", "a.a", "1,1");
    }

    @Test
    void doesNotShowSoftHyphens() {
        assertLines(0, "a&shy;a", "aa");
    }

    @Test
    void doesNotBreakBetweenElementsWithoutSpace() {
        assertLines(40, "aa a<b>a</b>a", "aa", "a|a|a");
    }

    @Test
    void breaksWhereThePageSaysSo() {
        assertLines(300, "a<br>a <br> a<br><br>a<br>", "a", "a", "a", "", "a");
    }

    @Test
    void alignsLines() {
        assertEquals(List.of(0.0), textPositions("left", "aa"));
        assertEquals(List.of(77.22), textPositions("right", "aa"));
        assertEquals(List.of(38.61), textPositions("center", "aa"));
        assertEquals(List.of(0.0), textPositions("right", "aaaaaaaaaaaaaaa"));
    }

    @Test
    void placesLinesInsideTheBlock() {
        Line line = lines(100, "margin-left: 10px; padding: 5px; text-align: right", "<b>t</b>a").get(0);
        assertEquals(95 - 5.69 - 11.39, line.x(), 0.001);
        assertEquals(5.69 + 11.39, line.width(), 0.001);
        assertEquals(line.x(), ((Fragment.Inline) line.fragments().get(0)).x());
        assertEquals(95 - 11.39, ((Fragment.Text) line.fragments().get(2)).x(), 0.001);
    }

    @Test
    void keepsTheHeightOfElementsThatGoOnInTheNextLine() {
        List<Line> lines = lines(20, "", "a <b style='line-height:50px'>a a</b> a");
        assertEquals(List.of(24.0, 50.0, 50.0, 24.0), lines.stream().map(Line::height).toList());
    }

    @Test
    void justifiesAllLinesButTheLast() {
        Line[] lines = lines(100, "text-align: justify", "aaa aaa aaa aaa a<br>a a").toArray(Line[]::new);
        assertEquals(100, lines[0].width(), 0.001);
        assertEquals(100 - 6 * 11.39, ((Fragment.Text) lines[0].fragments().get(0)).extraPerSpace() + 5.69, 0.001);
        assertEquals(0, ((Fragment.Text) lines[1].fragments().get(0)).extraPerSpace());
        assertEquals(0, ((Fragment.Text) lines[2].fragments().get(0)).extraPerSpace());
    }

    @Test
    void placesTextOnTheBaseline() {
        Line line = lines(300, "", "a<span style='font-size:40.96px'>a</span>").get(0);
        assertEquals(List.of(37.0, 37.0), line.fragments().stream()
                .filter(Fragment.Text.class::isInstance).map(f -> ((Fragment.Text) f).baseline()).toList());
        assertEquals(47, line.height());
    }

    @Test
    void usesTheLineHeight() {
        assertEquals(50, lines(300, "line-height: 50px", "a").get(0).height());
        assertEquals(10, lines(300, "line-height: 10px", "a").get(0).height());
        assertEquals(2 * 20.48, lines(300, "line-height: 2", "a").get(0).height(), 0.001);
        assertEquals(60, lines(300, "line-height: 50px", "<b style='line-height:60px'>a</b>").get(0).height());
    }

    @Test
    void putsBoxesAroundInlineElements() {
        Line line = lines(300, "", "a<b style='margin:5px;border:2px solid;padding:3px'>t</b>a").get(0);
        Fragment.Inline box = (Fragment.Inline) line.fragments().get(1);
        assertEquals(16.39, box.x(), 0.001);
        assertEquals(5.69 + 10, box.width(), 0.001);
        assertEquals(19 + 4 + 10, box.height());
        assertEquals(-5, box.y());
        assertEquals(24, line.height());
        assertEquals(16.39 + 5.69 + 10 + 5, ((Fragment.Text) line.fragments().get(3)).x(), 0.001);
    }

    @Test
    void splitsInlineElementsOverLines() {
        List<Fragment.Inline> boxes = inlineBoxes(lines(30, "", "<b style='padding:0 1px'>aa aa aa</b>"));
        assertEquals(List.of(true, false, false), boxes.stream().map(Fragment.Inline::start).toList());
        assertEquals(List.of(false, false, true), boxes.stream().map(Fragment.Inline::end).toList());
    }

    @Test
    void splitsInlineElementsAroundBlocks() {
        BlockBox block = layOut(300, "", "<b style='padding:0 1px'>a<div></div>a</b>");
        assertEquals(3, block.contents().size());
        List<Line> lines = new ArrayList<>(((Paragraph) block.contents().get(0)).lines());
        lines.addAll(((Paragraph) block.contents().get(2)).lines());
        List<Fragment.Inline> boxes = inlineBoxes(lines);
        assertEquals(List.of(true, false), boxes.stream().map(Fragment.Inline::start).toList());
        assertEquals(List.of(false, true), boxes.stream().map(Fragment.Inline::end).toList());
    }

    @Test
    void makesNoLineForEmptyElements() {
        assertTrue(lines(300, "", " <b> </b> ").isEmpty());
        assertTrue(lines(300, "", "<b style='padding:5px 0'></b>").isEmpty());
        assertEquals(1, lines(300, "", "<b style='padding-left:1px'></b>").size());
        assertEquals(1, lines(300, "", "<b style='padding-right:1px;margin-right:-1px'></b>").size());
    }

    @Test
    void endsElementsInTheLineOfTheBreakBeforeTheirEnd() {
        List<Line> lines = lines(300, "", "<b style='line-height:50px;padding-right:5px'>a<br></b>a");
        assertEquals(List.of(50.0, 24.0), lines.stream().map(Line::height).toList());
        assertTrue(inlineBoxes(lines).get(0).end());
        assertLines(30, "a <b style='padding-right:20px'>a<br></b>a", "a |a", "a");
        assertLines(30, "a <b style='padding-right:20px'>a </b>a", "a |a", "a");
        assertLines(30, "a <b style='padding-right:20px'>a </b>", "a", "a");
        assertLines(30, "a <b style='padding-right:20px'>a </b><br>a", "a", "a", "a");
        assertLines(30, "a <b style='padding-left:20px'><br></b>a", "a", "", "a");
        assertLines(0, "a <br>a", "a", "a");
    }

    private static void assertLines(int width, String content, String... expected) {
        assertEquals(List.of(expected), lines(width, "", content).stream()
                .map(line -> line.fragments().stream()
                        .filter(Fragment.Text.class::isInstance)
                        .map(fragment -> ((Fragment.Text) fragment).text())
                        .collect(Collectors.joining("|")))
                .toList(), content);
    }

    private static List<Double> textPositions(String align, String content) {
        return lines(100, "text-align: " + align, content).get(0).fragments().stream()
                .map(fragment -> Math.round(((Fragment.Text) fragment).x() * 1000) / 1000.0).toList();
    }

    private static List<Fragment.Inline> inlineBoxes(List<Line> lines) {
        return lines.stream().flatMap(line -> line.fragments().stream())
                .filter(Fragment.Inline.class::isInstance).map(Fragment.Inline.class::cast).toList();
    }

    private static List<Line> lines(int width, String css, String content) {
        List<Content> contents = layOut(width, css, content).contents();
        return ((Paragraph) contents.get(0)).lines();
    }

    private static BlockBox layOut(int width, String css, String content) {
        BlockBox html = BlockLayout.layOut(HtmlParser.parse("<style>body { margin: 0; font-size: 20.48px } b { font-weight: "
                + "normal } div {" + css + "}</style><div>" + content + "</div>"), width);
        BlockBox body = (BlockBox) html.contents().get(0);
        return (BlockBox) body.contents().get(0);
    }
}
