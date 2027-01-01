package pageengine.html;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PageFilesTest {

    @TempDir
    private Path folder;
    private PageFiles files;

    @BeforeEach
    void createFiles() throws IOException {
        Files.createDirectories(folder.resolve("site/a b"));
        Files.writeString(folder.resolve("secret.css"), "secret");
        Files.writeString(folder.resolve("site/one.css"), "one");
        Files.writeString(folder.resolve("site/a b/two.css"), "\uFEFFtwo");
        files = PageFiles.nextTo(folder.resolve("site/page.html"));
    }

    @Test
    void readsFilesInTheFolderOfThePage() {
        assertEquals("one", files.readText("one.css"));
        assertEquals("one", files.readText(" ./a%20b/../one.css?v=2#x "));
        assertEquals("two", files.readText("a b/two.css"));
    }

    @Test
    void readsNothingFromOutside() {
        assertNull(files.readText("../secret.css"));
        assertNull(files.readText("%2e%2e/secret.css"));
        assertNull(files.readText(folder.resolve("secret.css").toString()));
        assertNull(files.readText(folder.resolve("secret.css").toUri().toString()));
        assertNull(files.readText("https://example.com/one.css"));
        assertNull(files.readText("//example.com/one.css"));
        assertNull(PageFiles.NONE.readText("one.css"));
    }

    @Test
    void namesThatAreNoFilesGiveNothing() {
        for (String name : new String[] {"", " ", ".", "a b", "missing.css", "%", "%zz", "\0", "a%00b", "one.css%3Ax", "<>|*"}) {
            assertNull(files.read(name), name);
        }
    }
}
