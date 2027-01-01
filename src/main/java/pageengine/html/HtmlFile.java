package pageengine.html;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class HtmlFile {

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private HtmlFile() {
    }

    /** Reads the source of a page. Bytes that are not valid UTF-8 become replacement characters. */
    public static String read(Path file) throws IOException {
        if (Files.isDirectory(file)) {
            throw new IOException("This is a folder, not a page: " + file);
        }
        return decode(Files.readAllBytes(file));
    }

    static String decode(byte[] bytes) {
        String source = new String(bytes, StandardCharsets.UTF_8);
        return source.startsWith(BYTE_ORDER_MARK) ? source.substring(1) : source;
    }
}
