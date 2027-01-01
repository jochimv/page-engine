package pageengine.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import pageengine.html.Element;
import pageengine.style.Style;

/** The box of a block element. Position and size are those of the outer edge of its border. */
public final class BlockBox implements Content {

    private final Element element;
    private final Style style;
    private final List<Content> contents = new ArrayList<>();
    private double x;
    private double y = Double.NaN;
    private double width;
    private double height;

    BlockBox(Element element, Style style) {
        this.element = element;
        this.style = style;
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

    void setHeight(double newHeight) {
        height = newHeight;
    }

    public Element element() {
        return element;
    }

    public Style style() {
        return style;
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
