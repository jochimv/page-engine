package pageengine.layout;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.ToDoubleFunction;

import pageengine.style.Style;

/** Measures the items of a paragraph and cuts them into segments. */
final class Segmenter {

    private final double availableWidth;
    private final ToDoubleFunction<BlockBox> widthOfBoxes;
    private final List<Segment> segments = new ArrayList<>();
    private Segment current = new Segment();
    /** The elements around the current place, from the block inwards. */
    private final Deque<Style> openStyles = new ArrayDeque<>();
    /** The innermost element around both the previous and the next character. It decides if a line may end there. */
    private Style sharedStyle;
    private char previous;
    private char beforePrevious;

    private Segmenter(Style blockStyle, double availableWidth, ToDoubleFunction<BlockBox> widthOfBoxes) {
        this.availableWidth = availableWidth;
        this.widthOfBoxes = widthOfBoxes;
        openStyles.push(blockStyle);
        sharedStyle = blockStyle;
    }

    /**
     * @param availableWidth the width that percentages refer to
     * @param widthOfBoxes gives the width of blocks in the line, with their margins
     */
    static List<Segment> cut(List<InlineItem> items, Style blockStyle, double availableWidth,
            ToDoubleFunction<BlockBox> widthOfBoxes) {
        Segmenter segmenter = new Segmenter(blockStyle, availableWidth, widthOfBoxes);
        for (InlineItem item : items) {
            segmenter.add(item);
        }
        segmenter.segments.add(segmenter.current);
        return segmenter.segments;
    }

    private void add(InlineItem item) {
        switch (item) {
            case InlineItem.Text text -> addText(text);
            case InlineItem.Start start -> {
                openStyles.push(start.style());
                current.add(start(start));
            }
            case InlineItem.End end -> {
                if (!end.last()) {
                    separateStarts();
                }
                openStyles.pop();
                sharedStyle = openStyles.peek();
                // An element that ends right after a line break is not part of the new line any more.
                Segment segment = current.pieces().isEmpty() && !segments.isEmpty()
                        ? segments.get(segments.size() - 1) : current;
                segment.add(end(end));
            }
            case InlineItem.Box box -> {
                if (sharedStyle.text().whiteSpace().wraps()
                        && LineBreaks.allowedBetween(beforePrevious, previous, LineBreaks.BOX)) {
                    moveStartsToNewSegment();
                }
                current.add(new Piece.Box(box, widthOfBoxes.applyAsDouble(box.box())));
                sharedStyle = openStyles.peek();
                beforePrevious = previous;
                previous = LineBreaks.BOX;
            }
            case InlineItem.Symbol symbol -> current.add(new Piece.Symbol(symbol, Marker.symbolSize(symbol.style())
                    + symbol.style().fontSize() + 1));
            case InlineItem.LineBreak lineBreak -> {
                separateStarts();
                current.endLine();
                startSegment();
                previous = 0;
                beforePrevious = 0;
            }
        }
    }

    private void addText(InlineItem.Text item) {
        String text = item.text();
        double[] positions = item.style().font().positions(text);
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char written = text.charAt(i);
            char c = written == '\t' ? ' ' : written;
            if (sharedStyle.text().whiteSpace().wraps() && isBreakAllowed(c)) {
                if (i > start) {
                    current.add(new Piece.Text(item, positions, start, i));
                    startSegment();
                } else {
                    moveStartsToNewSegment();
                }
                start = i;
            }
            if (written == '\t') {
                if (i > start) {
                    current.add(new Piece.Text(item, positions, start, i));
                }
                current.add(new Piece.Tab(item, 0));
                start = i + 1;
            }
            sharedStyle = item.style();
            beforePrevious = previous;
            previous = c;
        }
        if (start < text.length()) {
            current.add(new Piece.Text(item, positions, start, text.length()));
        }
    }

    private boolean isBreakAllowed(char next) {
        return sharedStyle.text().breaksAnywhere() && !Character.isLowSurrogate(next)
                ? LineBreaks.allowedInsideWords(beforePrevious, previous, next)
                : LineBreaks.allowedBetween(beforePrevious, previous, next);
    }

    /** Lets the line end before elements that have started with padding at the end of a text, but have no content. */
    private void separateStarts() {
        if (previous == ' ' && current.widthOfStartsAtEnd() > 0) {
            moveStartsToNewSegment();
        }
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
