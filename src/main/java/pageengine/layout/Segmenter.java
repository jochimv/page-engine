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
            case InlineItem.Start start -> current.add(start(start));
            case InlineItem.End end -> {
                // An element that ends right after a line break is not part of the new line any more.
                Segment segment = current.pieces().isEmpty() && !segments.isEmpty()
                        ? segments.get(segments.size() - 1) : current;
                segment.add(end(end));
            }
            case InlineItem.LineBreak lineBreak -> {
                if (previous == ' ' && current.widthOfStartsAtEnd() > 0) {
                    moveStartsToNewSegment();
                }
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
                if (i > start) {
                    current.add(new Piece.Text(item, positions, start, i));
                    startSegment();
                } else {
                    moveStartsToNewSegment();
                }
                start = i;
            }
            beforePrevious = previous;
            previous = c;
        }
        current.add(new Piece.Text(item, positions, start, text.length()));
    }

    /** Keeps elements that have started, but have no content yet, together with the content that comes now. */
    private void moveStartsToNewSegment() {
        List<Piece> starts = current.removeStartsAtEnd();
        startSegment();
        starts.forEach(current::add);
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

    private Piece.Start start(InlineItem.Start item) {
        if (!item.first()) {
            return new Piece.Start(item, 0, false);
        }
        Style style = item.style();
        double margin = style.margin().left().toPx(availableWidth);
        double edge = style.border().left().width() + style.padding().left().toPx(availableWidth);
        return new Piece.Start(item, margin + edge, margin != 0 || edge != 0);
    }

    private Piece.End end(InlineItem.End item) {
        if (!item.last()) {
            return new Piece.End(item, 0, false);
        }
        Style style = item.style();
        double margin = style.margin().right().toPx(availableWidth);
        double edge = style.border().right().width() + style.padding().right().toPx(availableWidth);
        return new Piece.End(item, edge + margin, margin != 0 || edge != 0);
    }
}
