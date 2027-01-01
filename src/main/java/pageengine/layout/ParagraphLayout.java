package pageengine.layout;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.ToDoubleFunction;
import pageengine.style.Style;

/** Breaks a paragraph into lines. */
final class ParagraphLayout {

    /** Lets a text fit that is only too wide because of rounding. */
    private static final double TOLERANCE = 1.0 / 64;

    private final Style blockStyle;
    private final double x;
    private final double width;
    private final double indent;
    private final boolean alwaysVisible;
    private final List<Segment> segments;
    private final List<Line> lines = new ArrayList<>();
    private double y;
    /** What is in the current line so far. */
    private final List<Segment> line = new ArrayList<>();
    private double lineWidth;
    /** The inline elements that are open at the start of the next line. */
    private final List<InlineItem.Start> openElements = new ArrayList<>();

    /**
     * @param first whether the first line of the paragraph is the first one of the block
     * @param boxLayout lays out a block that stands in a line, and returns its width with the margins
     */
    ParagraphLayout(Paragraph paragraph, Style blockStyle, double x, double width, boolean first,
            ToDoubleFunction<BlockBox> boxLayout) {
        this.blockStyle = blockStyle;
        this.x = x;
        this.width = width;
        indent = first ? blockStyle.text().indent().toPx(width) : 0;
        alwaysVisible = paragraph.isAlwaysVisible();
        segments = Segmenter.cut(paragraph.items(), blockStyle, width, boxLayout);
    }

    /** Whether there will be any line at all. */
    boolean isVisible() {
        return alwaysVisible || segments.stream().anyMatch(Segment::isVisible);
    }

    List<Line> layOut(double top) {
        y = top;
        lineWidth = indent;
        Deque<Segment> waiting = new ArrayDeque<>(segments);
        while (!waiting.isEmpty()) {
            Segment segment = waiting.pop();
            segment.placeTabs(lineWidth);
            if (!line.isEmpty() && !fits(segment)) {
                finishLine(false);
                segment.placeTabs(lineWidth);
            }
            if (line.isEmpty() && !fits(segment)) {
                List<Segment> parts = segment.split(width - lineWidth + TOLERANCE);
                if (!parts.isEmpty()) {
                    line.add(parts.get(0));
                    finishLine(false);
                    waiting.push(parts.get(1));
                    continue;
                }
            }
            line.add(segment);
            lineWidth += segment.width();
            if (segment.endsLine()) {
                finishLine(true);
            }
        }
        if (line.stream().anyMatch(Segment::isVisible) || lines.isEmpty()) {
            finishLine(true);
        }
        return lines;
    }

    private boolean fits(Segment segment) {
        return lineWidth + segment.neededWidth() <= width + TOLERANCE;
    }

    private void finishLine(boolean last) {
        double lineIndent = lines.isEmpty() ? indent : 0;
        Line finished = new LineBuilder(blockStyle, width, openElements, line).build(x + lineIndent, y, width - lineIndent, last);
        lines.add(finished);
        y += finished.height();
        line.clear();
        lineWidth = 0;
    }
}
