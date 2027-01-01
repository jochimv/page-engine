package pageengine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {

    @TempDir
    private Path folder;
    private Path page;
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @BeforeEach
    void writePage() throws IOException {
        page = folder.resolve("page.html");
        Files.writeString(page, "<body id=top class='b a'><p style='margin:0;font-size:20.48px'>a <b>\u00e9</b>");
    }

    @Test
    void rendersAPicture() throws IOException {
        Path picture = folder.resolve("page.png");
        assertEquals(0, run("render", page.toString(), picture.toString(), "--width=300"), err.toString());
        BufferedImage image = ImageIO.read(picture.toFile());
        assertEquals(300, image.getWidth());
        assertEquals(40, image.getHeight());
    }

    @Test
    void alwaysRendersTheSamePicture() throws IOException {
        Path first = folder.resolve("1.png");
        Path second = folder.resolve("2.png");
        run("render", page.toString(), first.toString());
        run("render", page.toString(), second.toString());
        assertArrayEquals(Files.readAllBytes(first), Files.readAllBytes(second));
        assertEquals(800, ImageIO.read(first.toFile()).getWidth());
    }

    @Test
    void printsBoxes() {
        assertEquals(0, run("boxes", page.toString(), "--width=300"));
        assertEquals("""
                block html at 0,0 size 300x40
                  block body#top.a.b at 8,8 size 284x24
                    block p at 8,8 size 284x24
                      line at 8,8 size 28.47x24
                        text "a " at 8,8 size 17.08x24
                        inline b at 25.08,8 size 11.39x23
                        text "\u00e9" at 25.08,8 size 11.39x24
                """, out.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"));
    }

    @Test
    void explainsWrongCommands() {
        assertFails(2, "No command given.");
        assertFails(2, "Unknown command: paint", "paint");
        assertFails(2, "Unknown option: --height=3", "boxes", "x", "--height=3");
        assertFails(2, "render needs a page and the name of the picture.", "render", "x");
        for (String width : new String[] {"0", "-5", "5000", "", "99999999999", "a"}) {
            assertFails(2, "The width must be a number from 1 to 4096, not \"" + width + "\".", "boxes", "x", "--width=" + width);
        }
    }

    @Test
    void explainsMissingFiles() {
        String missing = folder.resolve("missing.html").toString();
        assertFails(1, "File or folder not found: " + missing, "boxes", missing);
        String picture = folder.resolve("missing").resolve("page.png").toString();
        assertFails(1, "File or folder not found: " + picture, "render", page.toString(), picture);
    }

    @Test
    void explainsFilesAndFoldersInTheWrongPlace() throws IOException {
        String file = page.toString();
        assertFails(1, "This is a folder, not a page: " + folder, "boxes", folder.toString());
        assertFails(1, "This is a folder, not a picture: " + folder, "render", file, folder.toString());
        assertFails(1, "This is a file, not a folder: " + file, "compare", file, folder.toString());
        assertFails(1, "This is a file, not a folder: " + file, "compare", folder.toString(), file);
        Path empty = Files.createDirectory(folder.resolve("empty"));
        assertFails(1, "There are no .html files in " + empty, "compare", empty.toString(), folder.toString());
        assertFails(1, "Not a valid file name: a\0b", "boxes", "a\0b");
    }

    private void assertFails(int exitCode, String message, String... args) {
        err.reset();
        assertEquals(exitCode, run(args));
        assertTrue(err.toString().startsWith(message), err.toString());
    }

    private int run(String... args) {
        return Main.run(args, new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true));
    }
}
