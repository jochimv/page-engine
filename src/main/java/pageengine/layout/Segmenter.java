package pageengine.layout;

import java.util.ArrayList;
import java.util.List;
import pageengine.font.FontFace;
import pageengine.style.Style;

/** Measures the items of a paragraph and cuts them into segments. */
final class Segmenter {

    private final double availableWidth;
    private final List<Segment> segments = new ArrayList<>();
    private Segment current = new Segment();
    private char previous;
    private char beforePrevious;

    private Segmenter(double availableWidth) {
        this.availableWidth = availableWidth;
    }

    /** @param availableWidth the width that percentages refer to */
    static List<Segment> cut(List<InlineItem> items, double availableWidth) {
        Segmenter segmenter = new Segmenter(availableWidth);
        for (InlineItem item : items) {
            segmenter.add(item);
        }
        segmenter.segments.add(segmenter.current);
        return segmenter.segments;
    }

    private void add(InlineItem item) {
        switch (item) {
            case InlineItem.Text text -> addText(text);
            case InlineItem.Start start -> current.add(new Piece.Start(start, start.first() ? leftEdge(start.style()) : 0));
            case InlineItem.End end -> current.add(new Piece.End(end, end.last() ? rightEdge(end.style()) : 0));
            case InlineItem.LineBreak lineBreak -> {
                current.endLine();
                startSegment();
                previous = 0;
                beforePrevious = 0;
            }
        }
    }

    private void addText(InlineItem.Text item) {
        String text = item.text();
        double[] positions = positions(item);
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (LineBreaks.allowedBetween(beforePrevious, previous, c)) {
                List<Piece> starts = List.of();
                if (i > start) {
                    current.add(new Piece.Text(item, positions, start, i));
                } else {
                    starts = current.removeStartsAtEnd();
                }
                startSegment();
                starts.forEach(current::add);
                start = i;
            }
            beforePrevious = previous;
            previous = c;
        }
        current.add(new Piece.Text(item, positions, start, text.length()));
    }

    private void startSegment() {
        segments.add(current);
        current = new Segment();
    }

    private static double[] positions(InlineItem.Text item) {
        Style style = item.style();
        double[] positions = FontFace.of(style.bold(), style.italic()).positions(item.text());
        for (int i = 0; i < positions.length; i++) {
            positions[i] *= style.fontSize() / FontFace.UNITS_PER_EM;
        }
        return positions;
    }

    private double leftEdge(Style style) {
        return style.margin().left().toPx(availableWidth) + style.border().left().width()
                + style.padding().left().toPx(availableWidth);
    }

    private double rightEdge(Style style) {
        return style.padding().right().toPx(availableWidth) + style.border().right().width()
                + style.margin().right().toPx(availableWidth);
    }
}
