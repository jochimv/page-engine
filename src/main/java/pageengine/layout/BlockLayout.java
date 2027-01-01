package pageengine.layout;

import pageengine.html.Element;
import pageengine.style.Sides;
import pageengine.style.Size;
import pageengine.style.Style;

/** Gives every block its position and size, as described in chapters 8 and 10 of CSS 2.2. */
public final class BlockLayout {

    /** What a percentage height of the root element refers to. */
    public static final int VIEWPORT_HEIGHT = 600;
    private static final double UNKNOWN = Double.NaN;

    private final VerticalFlow flow = new VerticalFlow();

    private BlockLayout() {
    }

    /** Returns the box of the root element, or null if the page is not displayed at all. */
    public static BlockBox layOut(Element html, double viewportWidth) {
        BlockBox root = BoxTreeBuilder.build(html);
        if (root != null) {
            new BlockLayout().layOutBlock(root, null, 0, viewportWidth, VIEWPORT_HEIGHT);
        }
        return root;
    }

    /**
     * @param parent null for the root, whose margins do not collapse with those inside
     * @param availableHeight the height that percentages refer to, or UNKNOWN if it depends on the content
     */
    private void layOutBlock(BlockBox box, BlockBox parent, double left, double availableWidth, double availableHeight) {
        Style style = box.style();
        Sides<Size> padding = style.padding();
        double leftEdge = style.border().left().width() + padding.left().toPx(availableWidth);
        double rightEdge = style.border().right().width() + padding.right().toPx(availableWidth);
        double topEdge = style.border().top().width() + padding.top().toPx(availableWidth);
        double bottomEdge = style.border().bottom().width() + padding.bottom().toPx(availableWidth);
        double contentWidth = placeHorizontally(box, left, availableWidth, leftEdge + rightEdge);
        double givenHeight = givenHeight(style, availableHeight);

        flow.addMargin(style.margin().top().toPx(availableWidth));
        flow.startBlock(box);
        if (parent == null || topEdge > 0) {
            flow.moveTo(flow.applyMargins() + topEdge);
        }
        for (Content content : box.contents()) {
            switch (content) {
                case BlockBox child -> layOutBlock(child, box, box.x() + leftEdge, contentWidth, givenHeight);
                case Paragraph paragraph -> layOutParagraph(paragraph, style, box.x() + leftEdge, contentWidth);
            }
        }
        placeBottom(box, parent, topEdge, givenHeight, bottomEdge);
        flow.addMargin(style.margin().bottom().toPx(availableWidth));
    }

    /** Finds the height of the box after its content, and decides which margins collapse through its bottom edge. */
    private void placeBottom(BlockBox box, BlockBox parent, double topEdge, double givenHeight, double bottomEdge) {
        if (Double.isNaN(givenHeight)) {
            if (parent == null || bottomEdge > 0) {
                flow.applyMargins();
            }
        } else if (box.hasTop()) {
            // The margins of the children end inside the box, whether there is room for them or not.
            flow.dropMargins();
        } else if (parent == null || bottomEdge + givenHeight > 0) {
            flow.applyMargins();
        }
        if (box.hasTop()) {
            // Negative margins can move the end of the content above its start.
            double contentHeight = Double.isNaN(givenHeight) ? Math.max(0, flow.y() - box.y() - topEdge) : givenHeight;
            box.setHeight(topEdge + contentHeight + bottomEdge);
            flow.moveTo(box.y() + box.height());
        } else if (parent.hasTop()) {
            flow.placeWaitingBlocks();
        }
    }

    private void layOutParagraph(Paragraph paragraph, Style blockStyle, double left, double width) {
        ParagraphLayout layout = new ParagraphLayout(paragraph, blockStyle, left, width);
        if (layout.isVisible()) {
            paragraph.setLines(layout.layOut(flow.applyMargins()));
            Line last = paragraph.lines().get(paragraph.lines().size() - 1);
            flow.moveTo(last.y() + last.height());
        }
    }

    /** Returns the width of the content. */
    private static double placeHorizontally(BlockBox box, double left, double availableWidth, double edges) {
        Style style = box.style();
        Size marginLeft = style.margin().left();
        Size marginRight = style.margin().right();
        double x = marginLeft.toPx(availableWidth);
        double margins = x + marginRight.toPx(availableWidth);
        double contentWidth;
        if (style.width() == Size.AUTO) {
            contentWidth = Math.max(0, availableWidth - margins - edges);
        } else {
            contentWidth = style.width().toPx(availableWidth);
            double free = Math.max(0, availableWidth - margins - edges - contentWidth);
            if (marginLeft == Size.AUTO) {
                x = marginRight == Size.AUTO ? free / 2 : free;
            }
        }
        box.placeHorizontally(left + x, contentWidth + edges);
        return contentWidth;
    }

    private static double givenHeight(Style style, double availableHeight) {
        return switch (style.height()) {
            case Size.Auto auto -> UNKNOWN;
            case Size.Px px -> px.amount();
            case Size.Percentage percentage -> percentage.toPx(availableHeight);
        };
    }
}
