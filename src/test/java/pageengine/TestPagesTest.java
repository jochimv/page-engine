package pageengine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import pageengine.html.HtmlParser;
import pageengine.html.PageFiles;
import pageengine.layout.BlockLayout;
import pageengine.paint.Painter;

class TestPagesTest {

    static List<Path> pages() throws IOException {
        try (Stream<Path> files = Files.list(Path.of("pages"))) {
            return files.filter(Files::isRegularFile).sorted().toList();
        }
    }

    @ParameterizedTest
    @MethodSource("pages")
    void rendersTheSamePictureEveryTime(Path page) throws IOException {
        int[] pixels = render(page);
        assertTrue(Arrays.stream(pixels).distinct().count() > 2, "The picture is empty");
        assertArrayEquals(pixels, render(page));
    }

    private static int[] render(Path page) throws IOException {
        BufferedImage image = Painter.paint(BlockLayout.layOut(HtmlParser.parse(Files.readString(page)), PageFiles.NONE, 800), 800);
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
}
