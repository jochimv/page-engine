package pageengine;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;
import pageengine.layout.BlockBox;
import pageengine.layout.BlockLayout;
import pageengine.paint.Painter;

/** No input may crash the engine or keep it busy forever. The random numbers are the same in every run. */
class RandomPagesTest {

    private static final int WIDTH = 120;
    private static final Duration LIMIT = Duration.ofSeconds(20);

    private static final List<String> HTML_PARTS = List.of("<", ">", "</", "/>", "<!--", "-->", "<!", "<?", "&", "&#", "&#x",
            ";", "&amp;", "&nbsp;", "\"", "'", "=", " ", "\n", "\0", "\uFFFF", "\uD800", "\u0301", "\u202E", "a", "word ",
            "long-word-", "<p>", "</p>", "<div>", "</div>", "<b>", "</b>", "<i>", "</i>", "<br>", "<hr>", "<ul>", "<li>",
            "</ul>", "<h1>", "</h1>", "<table>", "<tr>", "<td>", "</table>", "<style>", "</style>", "<title>", "</title>",
            "<html", "<body", "<head>", "</body>", "<div style='", "<b class=x style=\"", "<p id=y style='");
    private static final List<String> CSS_PARTS = List.of("{", "}", "(", ")", "[", "]", ";", ":", ",", ">", "*", ".x", "#y",
            "p", "div", "b", "+", "~", ":not(", ":nth-child(", "2n", ":first-child", "[title^=", "]", "::before", "{content:'x'}", "--a:", "var(--a)", "var(--b,", "calc(", " + ", " * ", "/*", "*/", "'", "\"", "\\", "\n", " ", "@media", "!important", "url(", "rgb(", "1", "-", "%",
            "em", "px", "e", "0", "99999999999", "-99999999999", "1e400", "inherit", "initial", "auto", "red", "#f00",
            "display:block;", "display:inline;", "display:none;", "width:", "height:", "margin:", "padding:", "border:",
            "border-left:", "color:", "background-color:", "font-size:", "line-height:", "text-align:", "solid ", "dashed ",
            "dotted ", "double ");
    private static final List<String> PROPERTIES = List.of("width", "height", "margin", "margin-top", "margin-left",
            "padding", "border", "border-left-width", "font-size", "line-height", "min-width", "max-width", "min-height",
            "max-height", "box-sizing", "letter-spacing", "text-indent", "white-space", "word-wrap", "text-decoration");
    private static final List<String> VALUES = List.of("0", "1px", "-1px", "0.01px", "1e30px", "-1e30px", "1e-300px", "1e400px",
            "99999999em", "-9999em", "100000%", "-100000%", "0.5em", "auto", "1e9px dashed red", "3px dotted", "1e9", "50%", "2rem",
            "1e9vw", "border-box", "calc(1e300px * 1e300)", "calc(50% - 1e9em)", "break-word", "pre", "pre-wrap", "nowrap", "underline dotted", "line-through double");

    private final Random random = new Random(20270101);

    @Test
    void survivesRandomPages() {
        for (int i = 0; i < 1500; i++) {
            render(join(HTML_PARTS, 60) + "<style>" + join(CSS_PARTS, 40) + "</style>" + join(HTML_PARTS, 60));
        }
    }

    @Test
    void survivesRandomStyles() {
        for (int i = 0; i < 1500; i++) {
            StringBuilder page = new StringBuilder();
            for (int j = 0; j < 8; j++) {
                page.append(pick(List.of("<div", "<b", "<p", "<hr"))).append(" style='");
                for (int k = 0; k < 4; k++) {
                    page.append(pick(PROPERTIES)).append(':').append(pick(VALUES)).append(';');
                }
                page.append("'>").append(pick(List.of("", "word ", "two words", "</div>", "</b>")));
            }
            render(page.toString());
        }
    }

    @Test
    void survivesDamagedTestPages() throws IOException {
        for (Path file : TestPagesTest.pages()) {
            String source = Files.readString(file);
            for (int i = 0; i < 25; i++) {
                StringBuilder page = new StringBuilder(source);
                for (int j = 0; j < 10; j++) {
                    int start = random.nextInt(page.length());
                    int end = Math.min(page.length(), start + random.nextInt(30));
                    switch (random.nextInt(3)) {
                        case 0 -> page.delete(start, end);
                        case 1 -> page.insert(random.nextInt(page.length()), page.substring(start, end));
                        default -> page.insert(start, pick(random.nextBoolean() ? HTML_PARTS : CSS_PARTS));
                    }
                }
                render(page.toString());
            }
        }
    }

    @Test
    void survivesLargeAmounts() {
        int many = 20_000;
        for (String part : List.of("<div>", "<b>", "<b><div>", "<p>a", "<ul><li>", "<table><tr><td>", "</div>", "</p>", "<br>",
                "a", "a ", "a-", "\u00A0", "&", "&#", "<", "</", "<!--", "<!-->", "<a b=c ", "<style>", "<style></style>",
                "<style>div div b { color: red }</style><div>", "<div style='margin:-1px'>a", "<b style='padding:1px'>a ")) {
            render(part.repeat(many));
        }
        for (String part : List.of("(", "{", "[", "a", "a ", "a>", "a,", "a{", "a{b:", "}", "/*", "/**/", "'", "\\", "@", "@a ",
                ".a", "a{width:1px}", "-", "1", "url(", "<!--")) {
            render("<style>" + part.repeat(many) + "</style><a>x");
            render("<p style=\"" + part.repeat(many) + "\">x");
            render("<p style=\"width:" + part.repeat(many) + "\">x");
        }
    }

    private String join(List<String> parts, int count) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < count; i++) {
            text.append(pick(parts));
        }
        return text.toString();
    }

    private String pick(List<String> parts) {
        return parts.get(random.nextInt(parts.size()));
    }

    private static void render(String source) {
        try {
            assertTimeoutPreemptively(LIMIT, () -> {
                BlockBox root = BlockLayout.layOut(HtmlParser.parse(source), PageFiles.NONE, WIDTH);
                if (root != null) {
                    checkNumbers(root);
                }
                BufferedImage image = Painter.paint(root, WIDTH);
                assertTrue(image.getHeight() >= 1);
                BoxPrinter.print(root);
            });
        } catch (Throwable e) {
            String start = source.substring(0, Math.min(source.length(), 3000));
            throw new AssertionError("Failed for this page: " + start, e);
        }
    }

    private static void checkNumbers(BlockBox box) {
        assertTrue(Double.isFinite(box.x()) && Double.isFinite(box.y()), box.element().name());
        assertTrue(box.width() >= 0 && box.height() >= 0, box.element().name());
        box.contents().forEach(content -> {
            if (content instanceof BlockBox child) {
                checkNumbers(child);
            }
        });
    }
}
