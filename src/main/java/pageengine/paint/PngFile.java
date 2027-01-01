package pageengine.paint;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

public final class PngFile {

    private PngFile() {
    }

    public static void write(BufferedImage image, Path file) throws IOException {
        if (Files.isDirectory(file)) {
            throw new IOException("This is a folder, not a picture: " + file);
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        Files.write(file, png.toByteArray());
    }
}
