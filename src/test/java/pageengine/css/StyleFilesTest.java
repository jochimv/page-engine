package pageengine.css;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pageengine.html.PageFiles;

/** Every rule here sets one width; the tests look at which of them are used in a window of 800 pixels. */
class StyleFilesTest {

    @TempDir
    private Path folder;

    @Test
    void importedRulesComeFirst() throws IOException {
        write("a.css", "p { width: 1px }");
        write("b.css", "p { width: 2px }");
        assertEquals(List.of(1, 2, 3), widths("@import 'a.css'; @import url(b.css); p { width: 3px }"));
        assertEquals(List.of(1, 2), widths("@charset 'x'; @IMPORT URL( 'a.css' ) ; @import\"b.css\""));
    }

    @Test
    void importsAfterARuleDoNotCount() throws IOException {
        write("a.css", "p { width: 1px }");
        assertEquals(List.of(3), widths("p { width: 3px } @import 'a.css';"));
        assertEquals(List.of(3), widths("@media all { p { width: 3px } } @import 'a.css';"));
        assertEquals(List.of(), widths("@media all { @import; }"));
    }

    @Test
    void importsCanDependOnTheWindow() throws IOException {
        write("a.css", "p { width: 1px }");
        assertEquals(List.of(1), widths("@import 'a.css' screen and (min-width: 800px);"));
        assertEquals(List.of(), widths("@import 'a.css' (max-width: 799px); @import url(a.css) print; @import;"));
    }

    @Test
    void importsAreLookedUpNextToTheirStyleSheet() throws IOException {
        write("x/a.css", "@import 'y/b.css'; @import '../c.css';");
        write("x/y/b.css", "p { width: 1px }");
        write("c.css", "p { width: 2px }");
        assertEquals(List.of(1, 2), widths("@import 'x/a.css';"));
    }

    @Test
    void styleSheetsThatImportThemselvesComeToAnEnd() throws IOException {
        write("a.css", "@import 'a.css'; @import 'a.css'; p { width: 1px }");
        List<Integer> widths = widths("@import 'a.css';");
        assertTrue(!widths.isEmpty() && widths.size() <= 500, "" + widths.size());
    }

    @Test
    void mediaRulesDependOnTheWidthOfTheWindow() {
        assertMedia(true, "");
        assertMedia(true, "all");
        assertMedia(true, "ONLY Screen");
        assertMedia(true, "(width: 800px)");
        assertMedia(true, "(min-width:50em) and (max-width: 50rem)");
        assertMedia(false, "(min-width: 801px)");
        assertMedia(false, "screen and (max-width: 799.5px)");
        assertMedia(false, "print");
        assertMedia(true, "not print");
        assertMedia(false, "not all and (min-width: 800px)");
        assertMedia(true, "print, (min-width: 1px)");
        assertMedia(true, "(unknown: (1)), screen");
    }

    @Test
    void unknownMediaQueriesDoNotMatch() {
        for (String query : new String[] {"(color)", "not (hover: hover)", "(min-width: 5%)", "(min-width)", "screen screen",
                "screen and", "and", "(min-width: 1px) or (max-width: 2px)", "screen,", ":"}) {
            assertMedia(query.equals("screen,"), query);
        }
    }

    @Test
    void mediaRulesCanBeNested() {
        assertEquals(List.of(1, 3), widths("@media screen { p { width: 1px } @media print { p { width: 2px } } } p { width: 3px }"));
        assertEquals(List.of(1), widths("@media screen { p { width: 1px"));
        assertEquals(List.of(), widths("@media screen; @media"));
        widths("@media all {".repeat(5000));
    }

    private void assertMedia(boolean expected, String query) {
        assertEquals(expected ? List.of(1, 2) : List.of(2), widths("@media " + query + " { p { width: 1px } } p { width: 2px }"),
                query);
    }

    private void write(String name, String content) throws IOException {
        Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private List<Integer> widths(String source) {
        return new CssParser(PageFiles.nextTo(folder.resolve("page.html")), 800).parseStyleSheet(source).stream()
                .flatMap(rule -> rule.declarations().stream())
                .map(declaration -> (int) ((Value.Length) ((Declaration.Known) declaration).value()).amount()).toList();
    }
}
