package pageengine.compare;

import java.util.List;
import java.util.Locale;

/** Writes the HTML page that shows all results. */
final class ReportPage {

    private static final String START = """
            <!DOCTYPE html>
            <html lang="en">
            <meta charset="utf-8">
            <title>Page Engine next to Chrome</title>
            <style>
            body { font: 15px/1.4 sans-serif; margin: 24px; color: #222 }
            table { border-collapse: collapse; margin: 12px 0 }
            th, td { padding: 4px 12px; border-bottom: 1px solid #ddd; text-align: left }
            td.number { text-align: right; font-variant-numeric: tabular-nums }
            .good { color: #187018 }
            .bad { color: #b00020; font-weight: bold }
            .pictures { display: flex; gap: 12px }
            figure { margin: 0; flex: 1; min-width: 0 }
            figure img { width: 100%; border: 1px solid #bbb }
            </style>
            <h1>Page Engine next to Chrome</h1>
            """;

    private final StringBuilder html = new StringBuilder(START);

    private ReportPage() {
    }

    static String write(List<PageResult> results, int width) {
        ReportPage page = new ReportPage();
        page.html.append("<p class=%s>%s</p>\n".formatted(
                results.stream().allMatch(PageResult::isGood) ? "good" : "bad", PageResult.summary(results)));
        page.html.append("<p>The pages are %d px wide. Pixels that differ are red in the picture of the differences.</p>\n"
                .formatted(width));
        page.writeSummary(results);
        results.forEach(page::writePage);
        return page.html.toString();
    }

    private void writeSummary(List<PageResult> results) {
        html.append("<table>\n<tr><th>Page<th>Blocks<th>Misplaced<th>Farthest block<th>Different pixels\n");
        for (PageResult result : results) {
            html.append("<tr><td><a href=\"#%s\">%s</a>".formatted(escape(result.name()), escape(result.name())));
            html.append("<td class=number>").append(result.blocks());
            html.append("<td class=\"number %s\">%s".formatted(result.isGood() ? "good" : "bad",
                    result.problem() != null ? "?" : result.misplaced().size()));
            html.append("<td class=number>").append(pixels(result.largestDistance()));
            html.append("<td class=number>").append(percent(result.differentPixels())).append('\n');
        }
        html.append("</table>\n");
    }

    private void writePage(PageResult result) {
        String name = escape(result.name());
        html.append("<h2 id=\"%s\">%s</h2>\n".formatted(name, name));
        html.append("<p>%s of the pixels differ.</p>\n".formatted(percent(result.differentPixels())));
        if (result.problem() != null) {
            html.append("<p class=bad>%s</p>\n".formatted(escape(result.problem())));
        }
        if (!result.misplaced().isEmpty()) {
            html.append("<table>\n<tr><th>Misplaced block<th>Engine<th>Chrome\n");
            for (PageResult.MisplacedBlock block : result.misplaced()) {
                html.append("<tr><td>%s<td>%s<td>%s\n".formatted(
                        escape(block.element()), box(block.engine()), box(block.chrome())));
            }
            html.append("</table>\n");
        }
        html.append("<div class=pictures>\n");
        for (String kind : List.of("Engine", "Chrome", "Difference")) {
            String file = name + "-" + kind.toLowerCase(Locale.ROOT) + ".png";
            html.append("<figure><figcaption>%s</figcaption><a href=\"%s\"><img src=\"%s\" alt=\"\"></a></figure>\n"
                    .formatted(kind, file, file));
        }
        html.append("</div>\n");
    }

    private static String box(Box box) {
        return box == null ? "not shown" : String.format(Locale.ROOT, "at %.2f, %.2f size %.2f \u00d7 %.2f",
                box.x(), box.y(), box.width(), box.height());
    }

    private static String pixels(double distance) {
        return Double.isInfinite(distance) ? "\u2013" : String.format(Locale.ROOT, "%.2f px", distance);
    }

    private static String percent(double share) {
        return String.format(Locale.ROOT, "%.2f%%", share * 100);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;");
    }
}
