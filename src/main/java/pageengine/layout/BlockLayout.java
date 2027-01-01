package pageengine.layout;

import pageengine.html.Element;
import pageengine.html.PageFiles;
import pageengine.style.Dimensions;
import pageengine.style.Sides;
import pageengine.style.Size;
import pageengine.style.Style;
import pageengine.style.Viewport;

/** Gives every block its position and size, as described in chapters 8 and 10 of CSS 2.2. */
public final class BlockLayout {

    /** What a percentage height of the root element refers to. */
    public static final int VIEWPORT_HEIGHT = 600;

    private final VerticalFlow flow = new VerticalFlow();

    private BlockLayout() {
    }

    /** Returns the box of the root element, or null if the page is not displayed at all. */
    public static BlockBox layOut(Element html, PageFiles files, double viewportWidth) {
        BlockBox root = BoxTreeBuilder.build(html, files, new Viewport(viewportWidth, VIEWPORT_HEIGHT));
        if (root != null) {
            new BlockLayout().layOutBlock(root, null, 0, viewportWidth, VIEWPORT_HEIGHT);
            root.applyOffsets();
        }
        return root;
    }

    /** Lays out a block that stands in a line, at the position zero, and returns its width with the margins. */
    private static double layOutInLine(BlockBox box, double availableWidth, double availableHeight) {
        Sides<Size> margin = box.style().margin();
        new BlockLayout().layOutBlock(box, null, 0, availableWidth, availableHeight);

        return box.x() + box.width() + margin.right().toPx(availableWidth);
    }

    /**
     * @param parent null for the root and for blocks in a line, whose margins do not collapse with those inside
     * @param availableHeight the height that percentages refer to, or NaN if it depends on the content
     */
    private void layOutBlock(BlockBox box, BlockBox parent, double left, double availableWidth, double availableHeight) {
        Style style = box.style();
        Sides<Size> padding = style.padding();
        double leftEdge = style.border().left().width() + padding.left().toPx(availableWidth);
        double rightEdge = style.border().right().width() + padding.right().toPx(availableWidth);
        double topEdge = style.border().top().width() + padding.top().toPx(availableWidth);
        double bottomEdge = style.border().bottom().width() + padding.bottom().toPx(availableWidth);
        if (style.offset() != null) {
            box.setOffset(style.offset().x(availableWidth), style.offset().y(availableHeight));
        }
        box.setEdges(new Sides<>(topEdge, rightEdge, bottomEdge, leftEdge));
        Dimensions dimensions = box.picture() == null ? style.dimensions() : PictureSize.of(box.picture(),
                style.dimensions(), availableWidth, availableHeight, leftEdge + rightEdge, topEdge + bottomEdge);
        double contentWidth = placeHorizontally(box, dimensions, left, availableWidth, leftEdge + rightEdge);
        Limits heights = Limits.ofHeight(dimensions, availableHeight, topEdge + bottomEdge);
        double givenHeight = heights.given();

        flow.addMargin(style.margin().top().toPx(availableWidth));
        flow.startBlock(box);
        // Margins inside of a box that hides what does not fit stay inside.
        boolean separate = parent == null || box.hidesOverflow();
        if (separate || topEdge > 0) {
            flow.moveTo(flow.applyMargins() + topEdge);
        }
        for (Content content : box.contents()) {
            switch (content) {
                case BlockBox child -> layOutBlock(child, box, box.x() + leftEdge, contentWidth, givenHeight);
                case Paragraph paragraph ->
                        layOutParagraph(box, paragraph, box.x() + leftEdge, contentWidth, givenHeight);
            }
        }
        if (box.hasMarker()) {
            makeRoomForMarker(box, topEdge);
            box.placeMarker(box.x() + leftEdge);
        }
        placeBottom(box, parent, separate, topEdge, heights, bottomEdge);
        box.setMarginBottom(style.margin().bottom().toPx(availableWidth));
        flow.addMargin(style.margin().bottom().toPx(availableWidth));
    }

    /** The marker is as high as a line of the list item, even if the first line in the item is lower or missing. */
    private void makeRoomForMarker(BlockBox box, double topEdge) {
        Line first = box.firstLine();
        if (first != null) {
            double missing = Baselines.heightAbove(box.style()) - (first.baseline() - box.y() - topEdge);
            if (missing > 0) {
                box.moveContentsBy(missing);
                flow.moveTo(flow.y() + missing);
            }
            return;
        }
        if (!box.hasTop()) {
            flow.placeWaitingBlocks();
            flow.moveTo(box.y());
        }
        flow.moveTo(Math.max(flow.y(), box.y() + topEdge + box.style().lineHeightInPx()));
    }

    /** Finds the height of the box after its content, and decides which margins collapse through its bottom edge. */
    private void placeBottom(BlockBox box, BlockBox parent, boolean separate, double topEdge, Limits heights,
            double bottomEdge) {
        boolean given = heights.isGiven();
        double smallestHeight = given ? heights.given() : heights.apply(0);
        if (box.hasTop() ? !given && (separate || bottomEdge > 0) : bottomEdge + smallestHeight > 0) {
            flow.applyMargins();
        }
        if (box.hasTop()) {
            // Negative margins can move the end of the content above its start.
            double contentHeight = Math.max(0, flow.y() - box.y() - topEdge);
            double height = given ? heights.given() : heights.apply(contentHeight);
            if (given || height != contentHeight) {
                // The margins of the children end inside the box, whether there is room for them or not.
                flow.dropMargins();
            }
            box.setHeight(topEdge + height + bottomEdge);
            flow.moveTo(box.y() + box.height());
        } else if (parent.hasTop()) {
            flow.placeWaitingBlocks();
        }
    }

    private void layOutParagraph(BlockBox block, Paragraph paragraph, double left, double width, double availableHeight) {
        boolean first = block.contents().get(0) == paragraph;
        ParagraphLayout layout = new ParagraphLayout(paragraph, block.style(), left, width, first,
                box -> layOutInLine(box, width, availableHeight));
        if (layout.isVisible()) {
            paragraph.setLines(layout.layOut(flow.applyMargins()));
            Line last = paragraph.lines().get(paragraph.lines().size() - 1);
            flow.moveTo(last.y() + last.height());
        }
    }

    /** Returns the width of the content. */
    private static double placeHorizontally(BlockBox box, Dimensions dimensions, double left, double availableWidth,
            double edges) {
        Size marginLeft = box.style().margin().left();
        Size marginRight = box.style().margin().right();
        boolean inLine = box.isInLine();
        double x = marginLeft.toPx(availableWidth);
        double margins = x + marginRight.toPx(availableWidth);
        Limits widths = Limits.ofWidth(dimensions, availableWidth, edges);
        double wholeWidth = Math.max(0, availableWidth - margins - edges);
        if (inLine && !widths.isGiven()) {
            PreferredWidth preferred = box.preferredWidth();
            wholeWidth = Math.min(Math.max(preferred.min(), wholeWidth), preferred.max());
        }
        double contentWidth = widths.isGiven() ? widths.given() : widths.apply(wholeWidth);
        if (!inLine && (widths.isGiven() || contentWidth != wholeWidth)) {
            double free = Math.max(0, availableWidth - margins - edges - contentWidth);
            if (marginLeft == Size.AUTO) {
                x = marginRight == Size.AUTO ? free / 2 : free;
            }
        }
        box.placeHorizontally(left + x, contentWidth + edges);
        return contentWidth;
    }
}
