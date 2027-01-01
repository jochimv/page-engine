package pageengine.layout;

import java.util.ArrayList;
import java.util.List;
import pageengine.style.Style;

/** Breaks a paragraph into lines. */
final class ParagraphLayout {

    /** Lets a text fit that is only too wide because of rounding. */
    private static final double TOLERANCE = 1.0 / 64;

    private final Style blockStyle;
    private final double x;
    private final double width;
    private final List<Segment> segments;
    private final List<Line> lines = new ArrayList<>();
    /** The inline elements that are open at the start of the next line. */
    private final List<InlineItem.Start> openElements = new ArrayList<>();

    ParagraphLayout(Paragraph paragraph, Style blockStyle, double x, double width) {
        this.blockStyle = blockStyle;
        this.x = x;
        this.width = width;
        segments = Segmenter.cut(paragraph.items(), width);
    }

    /** Whether there will be any line at all. */
    boolean isVisible() {
        return segments.stream().anyMatch(Segment::isVisible);
    }

    List<Line> layOut(double top) {
        double y = top;
        List<Segment> line = new ArrayList<>();
        double lineWidth = 0;
        for (Segment segment : segments) {
            if (!line.isEmpty() && lineWidth + segment.widthWithoutSpace() > width + TOLERANCE) {
                y = addLine(line, y, false);
                line.clear();
                lineWidth = 0;
            }
            line.add(segment);
            lineWidth += segment.width();
            if (segment.endsLine()) {
                y = addLine(line, y, true);
                line.clear();
                lineWidth = 0;
            }
        }
        if (line.stream().anyMatch(Segment::isVisible)) {
            addLine(line, y, true);
        }
        return lines;
    }

    /** Returns the position below the line. */
    private double addLine(List<Segment> lineSegments, double y, boolean last) {
        Line line = new LineBuilder(blockStyle, width, openElements, lineSegments).build(x, y, last);
        lines.add(line);
        return y + line.height();
    }
}
