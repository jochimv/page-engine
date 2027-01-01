package pageengine.layout;

import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;
import pageengine.style.Dimensions;
import pageengine.style.Sides;
import pageengine.style.Size;
import pageengine.style.Style;

/**
 * How wide something is if its lines are broken wherever that is possible, and if they are not broken at all. Percentages
 * count as zero here, because what they refer to is not known yet.
 */
record PreferredWidth(double min, double max) {

    static PreferredWidth ofContent(BlockBox box) {
        double min = 0;
        double max = 0;
        for (Content content : box.contents()) {
            PreferredWidth width = switch (content) {
                case BlockBox child -> withEdges(child);
                case Paragraph paragraph -> ofParagraph(paragraph, box.style(), box.contents().get(0) == paragraph);
            };
            min = Math.max(min, width.min);
            max = Math.max(max, width.max);
        }
        return new PreferredWidth(min, max);
    }

    /** The width of a box with its padding, border and margins. */
    static PreferredWidth withEdges(BlockBox box) {
        Style style = box.style();
        Sides<Size> margin = style.margin();
        Sides<Size> padding = style.padding();
        double edges = style.border().left().width() + style.border().right().width()
                + padding.left().toPx(0) + padding.right().toPx(0);
        double margins = margin.left().toPx(0) + margin.right().toPx(0);
        if (box.picture() != null) {
            return ofPicture(box, edges, margins);
        }
        Limits limits = Limits.ofWidth(style.dimensions(), Double.NaN, edges);
        PreferredWidth content = limits.isGiven() ? new PreferredWidth(limits.given(), limits.given()) : box.preferredWidth();
        return new PreferredWidth(limits.apply(content.min) + edges + margins, limits.apply(content.max) + edges + margins);
    }

    /** A picture with a percentage as its width can become as small as necessary. */
    private static PreferredWidth ofPicture(BlockBox box, double edges, double margins) {
        Dimensions wanted = box.style().dimensions();
        double width = PictureSize.of(box.picture(), wanted, Double.NaN, Double.NaN, edges, 0).width().toPx(0);
        boolean flexible = Stream.of(wanted.width(), wanted.maxWidth())
                .anyMatch(size -> size != Size.AUTO && Double.isNaN(size.toPx(Double.NaN)));
        return new PreferredWidth((flexible ? 0 : width) + edges + margins, width + edges + margins);
    }

    private static PreferredWidth ofParagraph(Paragraph paragraph, Style blockStyle, boolean first) {
        double indent = first ? blockStyle.text().indent().toPx(0) : 0;
        double min = 0;
        double start = indent;
        for (Segment segment : cut(paragraph, blockStyle, box -> withEdges(box).min)) {
            segment.placeTabs(start);
            min = Math.max(min, start + segment.neededWidth());
            start = 0;
        }
        double max = 0;
        double x = indent;
        for (Segment segment : cut(paragraph, blockStyle, box -> withEdges(box).max)) {
            segment.placeTabs(x);
            max = Math.max(max, x + segment.widthWithoutSpaceAtEnd());
            x = segment.endsLine() ? 0 : x + segment.width();
        }
        return new PreferredWidth(min, max);
    }

    private static List<Segment> cut(Paragraph paragraph, Style blockStyle, ToDoubleFunction<BlockBox> widthOfBoxes) {
        return Segmenter.cut(paragraph.items(), blockStyle, 0, widthOfBoxes);
    }
}
