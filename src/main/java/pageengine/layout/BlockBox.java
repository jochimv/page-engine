package pageengine.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import pageengine.html.Element;
import pageengine.image.Picture;
import pageengine.style.Offset;
import pageengine.style.Sides;
import pageengine.style.Style;

/** The box of a block element. Position and size are those of the outer edge of its border. */
public final class BlockBox implements Content {

    private final Element element;
    private final Style style;
    private final Picture picture;
    private final List<Content> contents = new ArrayList<>();
    private double x;
    private double y = Double.NaN;
    private double width;
    private double height;
    private double marginBottom;
    private Sides<Double> edges;
    /** How {@code position: relative} moves the box, for itself and for the inline elements around it. */
    private final List<Offset> offsets = new ArrayList<>();
    private double offsetX;
    private double offsetY;
    private final Marker marker;
    private Fragment placedMarker;
    private PreferredWidth preferredWidth;

    /** @param marker what stands outside of the box in front of its first line, or null */
    BlockBox(Element element, Style style, Marker marker) {
        this(element, style, marker, null);
    }

    /** Makes the box of a picture, which has no other content. */
    BlockBox(Element element, Style style, Picture picture) {
        this(element, style, null, picture);
    }

    private BlockBox(Element element, Style style, Marker marker, Picture picture) {
        this.element = element;
        this.style = style;
        this.marker = marker;
        this.picture = picture;
        moveWith(style.offset());
    }

    /** Places the marker next to the first line, if there is one. */
    void placeMarker(double contentLeft) {
        Line first = firstLine();
        if (marker != null && first != null) {
            placedMarker = marker.placedBefore(contentLeft, first.baseline());
        }
    }

    boolean hasMarker() {
        return marker != null;
    }

    void moveContentsBy(double dy) {
        contents.forEach(content -> content.moveBy(0, dy));
    }

    /** The first line in the box, or null. */
    Line firstLine() {
        for (Content content : contents) {
            Line line = switch (content) {
                case BlockBox child -> child.firstLine();
                case Paragraph paragraph -> paragraph.lines().isEmpty() ? null : paragraph.lines().get(0);
            };
            if (line != null) {
                return line;
            }
        }
        return null;
    }

    /**
     * The distance from the upper end of the top margin to the baseline of a box that stands in a line: the baseline of its
     * last line or, without any line, the lower end of the bottom margin. The box has to be laid out at the position zero.
     */
    double baseline() {
        double last = lastBaseline();
        return Double.isNaN(last) ? bottomWithMargin() : last;
    }

    /** The baseline of the last line, or NaN. A box that hides what does not fit counts as a line of its own. */
    private double lastBaseline() {
        if (hidesOverflow()) {
            return bottomWithMargin();
        }
        for (int i = contents.size() - 1; i >= 0; i--) {
            double baseline = switch (contents.get(i)) {
                case BlockBox child -> child.lastBaseline();
                case Paragraph paragraph -> paragraph.lines().isEmpty() ? Double.NaN
                        : paragraph.lines().get(paragraph.lines().size() - 1).baseline();
            };
            if (!Double.isNaN(baseline)) {
                return baseline;
            }
        }
        return Double.NaN;
    }

    /** What hangs over the edges of the root element or the body only ends at the edge of the picture. */
    public boolean hidesOverflow() {
        return style.effects().hidesOverflow() && !element.name().equals("html") && !element.name().equals("body");
    }

    /** The lower end of the bottom margin. For a box that is laid out at the position zero, this is its whole height. */
    double bottomWithMargin() {
        return y + height + marginBottom;
    }

    void setMarginBottom(double newMargin) {
        marginBottom = newMargin;
    }

    /** How much room the content needs. */
    PreferredWidth preferredWidth() {
        if (preferredWidth == null) {
            preferredWidth = PreferredWidth.ofContent(this);
        }
        return preferredWidth;
    }

    @Override
    public void moveBy(double dx, double dy) {
        x += dx;
        y += dy;
        if (placedMarker != null) {
            placedMarker = placedMarker.movedBy(dx, dy);
        }
        contents.forEach(content -> content.moveBy(dx, dy));
    }

    /** What stands in front of a list item, or null. */
    public Fragment marker() {
        return placedMarker;
    }

    void add(Content content) {
        contents.add(content);
    }

    void placeHorizontally(double newX, double newWidth) {
        x = newX;
        width = newWidth;
    }

    void placeTop(double newY) {
        y = newY;
    }

    /** Whether the top edge is known. It is not while margins further down can still move it. */
    boolean hasTop() {
        return !Double.isNaN(y);
    }

    /** @param offset null for no offset */
    void moveWith(Offset offset) {
        if (offset != null) {
            offsets.add(offset);
        }
    }

    /** Finds out how far the box has to be moved once everything has its normal position. */
    void findOffset(double availableWidth, double availableHeight) {
        offsetX = offsets.stream().mapToDouble(offset -> offset.x(availableWidth)).sum();
        offsetY = offsets.stream().mapToDouble(offset -> offset.y(availableHeight)).sum();
    }

    /** Moves this box and all boxes inside by their offsets. */
    void applyOffsets() {
        if (offsetX != 0 || offsetY != 0) {
            moveBy(offsetX, offsetY);
        }
        for (Content content : contents) {
            switch (content) {
                case BlockBox child -> child.applyOffsets();
                case Paragraph paragraph -> paragraph.lines().stream().flatMap(line -> line.fragments().stream())
                        .forEach(fragment -> {
                            if (fragment instanceof Fragment.Box(BlockBox box)) {
                                box.applyOffsets();
                            }
                        });
            }
        }
    }

    void setEdges(Sides<Double> newEdges) {
        edges = newEdges;
    }

    /** How thick border and padding are together on every side. */
    public Sides<Double> edges() {
        return edges;
    }

    void setHeight(double newHeight) {
        height = newHeight;
    }

    public Element element() {
        return element;
    }

    public Style style() {
        return style;
    }

    /** The picture that fills the box, or null. */
    public Picture picture() {
        return picture;
    }

    /** Whether the box stands in a line like a letter. Of the inline elements, only pictures have a box of this kind. */
    boolean isInLine() {
        return style.display() == Style.Display.INLINE_BLOCK || style.display() == Style.Display.INLINE;
    }

    public List<Content> contents() {
        return Collections.unmodifiableList(contents);
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }
}
