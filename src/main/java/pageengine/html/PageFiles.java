package pageengine.html;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** The files that a page can use: those in its own folder and the folders inside of it. */
public final class PageFiles {

    /** For pages that cannot use any files. */
    public static final PageFiles NONE = new PageFiles(null);

    private final Path folder;

    private PageFiles(Path folder) {
        this.folder = folder;
    }

    public static PageFiles nextTo(Path page) {
        return new PageFiles(page.toAbsolutePath().normalize().getParent());
    }

    /** Returns the content of a file, or null if there is no such file or the page is not allowed to read it. */
    public byte[] read(String address) {
        try {
            Path file = find(address);
            return file == null ? null : Files.readAllBytes(file);
        } catch (IOException e) {
            return null;
        }
    }

    /** Returns the content of a text file in UTF-8, or null. */
    public String readText(String address) {
        byte[] bytes = read(address);
        return bytes == null ? null : HtmlFile.decode(bytes);
    }

    private Path find(String address) {
        String name = address.strip().replaceFirst("[?#].*", "");
        // A colon would be part of an internet address, a drive or a hidden stream of a file.
        if (folder == null || name.isEmpty() || name.contains(":")) {
            return null;
        }
        try {
            Path file = folder.resolve(decode(name)).normalize();
            return file.startsWith(folder) && Files.isRegularFile(file) ? file : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    private static String decode(String name) {
        try {
            String decoded = URLDecoder.decode(name.replace("+", "%2B"), StandardCharsets.UTF_8);
            return decoded.contains(":") ? "" : decoded;
        } catch (IllegalArgumentException e) {
            return name;
        }
    }
}
