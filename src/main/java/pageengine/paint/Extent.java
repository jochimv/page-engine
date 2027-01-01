package pageengine.paint;

import java.awt.Rectangle;
import pageengine.layout.BlockBox;
import pageengine.layout.Content;
import pageengine.layout.Fragment;
import pageengine.layout.Line;
import pageengine.layout.Paragraph;
import pageengine.style.Effects;

/** Finds out how far down a box reaches together with everything in it, and which part of the picture that needs. */
final class Extent {

    /** Room for what hangs over the edges of a line, such as letters that are larger than the line, in font sizes. */
    private static final int LINE_OVERHANG = 2;

    private double top = Double.POSITIVE_INFINITY;
    private double bottom = Double.NEGATIVE_INFINITY;

    private Extent() {
    }

    /** The lowest point of the boxes, as it counts for the height of a page. */
    static double bottomOf(BlockBox box) {
        double bottom = box.y() + box.height();
        if (box.hidesOverflow()) {
            return bottom;
        }
        for (Content content : box.contents()) {
            bottom = Math.max(bottom, switch (content) {
                case BlockBox child -> bottomOf(child);
                case Paragraph paragraph -> paragraph.lines().stream().mapToDouble(Extent::bottomOf).max().orElse(0);
            });
        }
        return bottom;
    }

    private static double bottomOf(Line line) {
        return line.fragments().stream().mapToDouble(fragment -> fragment instanceof Fragment.Box(BlockBox box)
                ? bottomOf(box) : 0).reduce(line.y() + line.height(), Math::max);
    }

    /** The rows of the picture in which something of the box can be seen. */
    static Rectangle of(BlockBox box, Rectangle picture) {
        Extent extent = new Extent();
        extent.add(box);
        double top = Math.clamp(Math.floor(extent.top), picture.getMinY(), picture.getMaxY());
        double bottom = Math.clamp(Math.ceil(extent.bottom), top, picture.getMaxY());
        return new Rectangle(picture.x, (int) top, picture.width, (int) (bottom - top));
    }

    private void add(BlockBox box) {
        double shadow = 0;
        for (Effects.Shadow each : box.style().effects().shadows()) {
            shadow = Math.max(shadow, Math.abs(each.y()) + Math.max(0, each.spread()) + 2 * each.blur() + 2);
        }
        add(box.y() - shadow, box.y() + box.height() + shadow);
        for (Content content : box.contents()) {
            switch (content) {
                case BlockBox child -> add(child);
                case Paragraph paragraph -> paragraph.lines().forEach(this::add);
            }
        }
    }

    private void add(Line line) {
        add(line.y(), line.y() + line.height());
        for (Fragment fragment : line.fragments()) {
            switch (fragment) {
                case Fragment.Text text -> add(text.baseline() - LINE_OVERHANG * text.style().fontSize(),
                        text.baseline() + LINE_OVERHANG * text.style().fontSize());
                case Fragment.Box(BlockBox box) -> add(box);
                case Fragment.Inline inline -> add(inline.y(), inline.y() + inline.height());
                case Fragment.Symbol symbol -> add(symbol.y(), symbol.y() + symbol.size());
            }
        }
    }

    private void add(double newTop, double newBottom) {
        top = Math.min(top, newTop);
        bottom = Math.max(bottom, newBottom);
    }
}
