package pageengine.compare;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import pageengine.layout.BlockLayout;

/** The installed Chrome, started without a window and controlled over its debugging connection. */
final class Chrome implements AutoCloseable {

    private static final int START_SECONDS = 30;

    /** Waits for the font, then lists the position of every element, or "-" for elements without a box. */
    private static final String LIST_ELEMENTS = """
            Promise.all([...document.fonts].map(font => font.load())).then(() =>
                [...document.querySelectorAll('html, body, body *')].map(element => {
                    const box = element.getBoundingClientRect();
                    return element.getClientRects().length == 0 ? '-' : [box.x, box.y, box.width, box.height].join(' ');
                }).join(','))""";

    private final Path folder;
    private final Process process;
    private final ChromeConnection connection;

    private Chrome(Path folder, Process process, ChromeConnection connection) {
        this.folder = folder;
        this.process = process;
        this.connection = connection;
    }

    /** What Chrome makes of a page. The boxes are in the order of the elements, and null for elements without one. */
    record Capture(BufferedImage image, List<Box> boxes) {
    }

    static Chrome start() throws IOException, InterruptedException {
        Path folder = Files.createTempDirectory("page-engine-chrome");
        Process process = new ProcessBuilder(findProgram(), "--headless=new", "--remote-debugging-port=0",
                "--user-data-dir=" + folder, "--no-first-run", "--no-default-browser-check", "--hide-scrollbars",
                "--force-device-scale-factor=1", "--force-color-profile=srgb", "--disable-lcd-text",
                "--font-render-hinting=none", "--disable-background-networking", "--disable-component-update",
                "--disable-sync", "--host-resolver-rules=MAP * ~NOTFOUND", "about:blank")
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        try {
            return new Chrome(folder, process, ChromeConnection.open(findPageAddress(folder, process)));
        } catch (IOException | InterruptedException e) {
            stop(process, folder);
            throw e;
        }
    }

    private static String findProgram() throws IOException {
        List<String> candidates = new ArrayList<>();
        String given = System.getenv("CHROME");
        if (given != null) {
            candidates.add(given);
        } else {
            Stream.of("ProgramFiles", "ProgramFiles(x86)", "LocalAppData").map(System::getenv).filter(Objects::nonNull)
                    .forEach(parent -> candidates.add(parent + "\\Google\\Chrome\\Application\\chrome.exe"));
            for (String directory : Objects.requireNonNullElse(System.getenv("PATH"), "").split(File.pathSeparator)) {
                for (String name : List.of("google-chrome", "google-chrome-stable", "chromium", "chromium-browser")) {
                    candidates.add(directory + File.separator + name);
                }
            }
        }
        return candidates.stream().filter(candidate -> new File(candidate).isFile()).findFirst().orElseThrow(
                () -> new IOException("Chrome was not found. Set the environment variable CHROME to its program file."));
    }

    /** Chrome writes the port that it has chosen into a file, and then lists its open pages there. */
    private static URI findPageAddress(Path folder, Process process) throws IOException, InterruptedException {
        Path portFile = folder.resolve("DevToolsActivePort");
        HttpClient client = HttpClient.newHttpClient();
        for (long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(START_SECONDS); System.nanoTime() < end;) {
            if (!process.isAlive()) {
                throw new IOException("Chrome ended right after its start with exit code " + process.exitValue());
            }
            List<String> lines = Files.exists(portFile) ? Files.readAllLines(portFile) : List.of();
            if (lines.size() >= 2) {
                URI list = URI.create("http://127.0.0.1:" + lines.get(0) + "/json/list");
                String pages = client.send(HttpRequest.newBuilder(list).build(), HttpResponse.BodyHandlers.ofString()).body();
                Matcher address = Pattern.compile("ws://[^\"]+/devtools/page/[^\"]+").matcher(pages);
                if (address.find()) {
                    return URI.create(address.group());
                }
            }
            Thread.sleep(50);
        }
        throw new IOException("Chrome did not answer within " + START_SECONDS + " seconds");
    }

    /**
     * @param file where the page comes from, so that Chrome finds the files next to it
     * @param pictureHeight how much of the page the picture shows
     */
    Capture capture(String pageSource, Path file, int width, int pictureHeight) throws IOException, InterruptedException {
        Path page = folder.resolve("page.html");
        Files.writeString(page, FontStyle.addTo(pageSource, file), StandardCharsets.UTF_8);
        connection.send("Page.enable", "");
        connection.send("Emulation.setScriptExecutionDisabled", "\"value\":true");
        connection.send("Emulation.setDeviceMetricsOverride",
                "\"width\":%d,\"height\":%d,\"deviceScaleFactor\":1,\"mobile\":false".formatted(width, BlockLayout.VIEWPORT_HEIGHT));
        connection.sendAndWaitFor("Page.loadEventFired", "Page.navigate", "\"url\":\"" + page.toUri() + "\"");
        String boxes = ChromeConnection.stringIn(connection.send("Runtime.evaluate",
                "\"awaitPromise\":true,\"expression\":\"" + LIST_ELEMENTS.replace("\n", " ") + "\""), "value");
        String png = ChromeConnection.stringIn(connection.send("Page.captureScreenshot", ("\"captureBeyondViewport\":true,"
                + "\"clip\":{\"x\":0,\"y\":0,\"width\":%d,\"height\":%d,\"scale\":1}").formatted(width, pictureHeight)), "data");
        return new Capture(ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(png))),
                Stream.of(boxes.split(",")).map(Box::parse).toList());
    }

    @Override
    public void close() throws IOException, InterruptedException {
        connection.close();
        stop(process, folder);
    }

    private static void stop(Process process, Path folder) throws InterruptedException {
        process.descendants().forEach(ProcessHandle::destroy);
        process.destroy();
        process.waitFor(10, TimeUnit.SECONDS);
        // Windows keeps files locked for a moment after a program has ended.
        for (int attempt = 0; attempt < 20 && !delete(folder); attempt++) {
            Thread.sleep(100);
        }
    }

    private static boolean delete(Path folder) {
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(file);
            }
            return true;
        } catch (IOException | UncheckedIOException e) {
            return false;
        }
    }
}
