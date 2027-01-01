package pageengine.compare;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import pageengine.html.Element;
import pageengine.html.HtmlFile;
import pageengine.html.HtmlParser;
import pageengine.html.Node;
import pageengine.html.PageFiles;
import pageengine.layout.BlockBox;
import pageengine.layout.BlockLayout;
import pageengine.layout.Content;
import pageengine.layout.Fragment;
import pageengine.layout.Paragraph;
import pageengine.paint.Painter;
import pageengine.paint.PngFile;

/** Draws pages with the engine and with Chrome, and writes a report about the differences. */
public final class Comparison {

    private final Path report;
    private final int width;
    private final Chrome chrome;

    private Comparison(Path report, int width, Chrome chrome) {
        this.report = report;
        this.width = width;
        this.chrome = chrome;
    }

    /** Returns whether all blocks are where Chrome puts them. */
    public static boolean run(Path pages, Path report, int width, PrintStream out) throws IOException, InterruptedException {
        List<Path> files;
        try (Stream<Path> all = Files.list(pages)) {
            files = all.filter(file -> file.toString().endsWith(".html")).sorted().toList();
        }
        if (files.isEmpty()) {
            throw new IOException("There are no .html files in " + pages);
        }
        Files.createDirectories(report);
        List<PageResult> results = new ArrayList<>();
        try (Chrome chrome = Chrome.start()) {
            Comparison comparison = new Comparison(report, width, chrome);
            for (Path file : files) {
                PageResult result = comparison.compare(file);
                out.println(describe(result));
                results.add(result);
            }
        }
        Path index = report.resolve("index.html");
        Files.writeString(index, ReportPage.write(results, width));
        out.println(PageResult.summary(results));
        out.println("Report: " + index);
        return results.stream().allMatch(PageResult::isGood);
    }

    private static String describe(PageResult result) {
        String blocks = result.problem() != null ? result.problem() : String.format(Locale.ROOT,
                "%d of %d blocks misplaced, at most %.2f px away", result.misplaced().size(), result.blocks(),
                result.largestDistance());
        return String.format(Locale.ROOT, "%-32s %s, %.2f%% of the pixels differ",
                result.name(), blocks, result.differentPixels() * 100);
    }

    private PageResult compare(Path file) throws IOException, InterruptedException {
        String name = file.getFileName().toString().replaceFirst("\\.html$", "");
        String source = HtmlFile.read(file);
        Element html = HtmlParser.parse(source);
        BlockBox root = BlockLayout.layOut(html, PageFiles.nextTo(file), width);
        BufferedImage picture = Painter.paint(root, width);
        Chrome.Capture capture = chrome.capture(source, file, width, picture.getHeight());
        PictureDifference difference = PictureDifference.between(picture, capture.image());
        PngFile.write(picture, report.resolve(name + "-engine.png"));
        PngFile.write(capture.image(), report.resolve(name + "-chrome.png"));
        PngFile.write(difference.image(), report.resolve(name + "-difference.png"));
        return compareBlocks(name, html, root, capture.boxes(), difference.share());
    }

    static PageResult compareBlocks(String name, Element html, BlockBox root, List<Box> chromeBoxes, double share) {
        List<Element> elements = new ArrayList<>(List.of(html));
        collectElements((Element) html.children().get(1), elements);
        if (elements.size() != chromeBoxes.size()) {
            return new PageResult(name, share, 0, List.of(), 0, "The blocks cannot be compared: the engine reads "
                    + elements.size() + " elements from this page, and Chrome " + chromeBoxes.size());
        }
        Map<Element, BlockBox> blocks = new IdentityHashMap<>();
        if (root != null) {
            collectBlocks(root, blocks);
        }
        List<PageResult.MisplacedBlock> misplaced = new ArrayList<>();
        double largestDistance = 0;
        for (int i = 0; i < elements.size(); i++) {
            BlockBox block = blocks.get(elements.get(i));
            if (block != null) {
                Box engineBox = new Box(block.x(), block.y(), block.width(), block.height());
                Box chromeBox = chromeBoxes.get(i);
                double distance = chromeBox == null ? Double.POSITIVE_INFINITY : engineBox.distanceTo(chromeBox);
                largestDistance = Math.max(largestDistance, distance);
                if (distance > PageResult.ALLOWED_DISTANCE) {
                    misplaced.add(new PageResult.MisplacedBlock(describe(elements.get(i)), engineBox, chromeBox));
                }
            }
        }
        return new PageResult(name, share, blocks.size(), misplaced, largestDistance, null);
    }

    /** Lists the element and everything in it in the order of the page, as Chrome does. */
    private static void collectElements(Element element, List<Element> elements) {
        elements.add(element);
        for (Node child : element.children()) {
            if (child instanceof Element childElement) {
                collectElements(childElement, elements);
            }
        }
    }

    private static void collectBlocks(BlockBox box, Map<Element, BlockBox> blocks) {
        blocks.put(box.element(), box);
        for (Content content : box.contents()) {
            switch (content) {
                case BlockBox child -> collectBlocks(child, blocks);
                case Paragraph paragraph -> paragraph.lines().forEach(line -> line.fragments().forEach(fragment -> {
                    if (fragment instanceof Fragment.Box(BlockBox child)) {
                        collectBlocks(child, blocks);
                    }
                }));
            }
        }
    }

    private static String describe(Element element) {
        String text = element.textContent().strip().replaceAll("\\s+", " ");
        return "<" + element.name() + "> " + (text.length() > 40 ? text.substring(0, 40) + "\u2026" : text);
    }
}
