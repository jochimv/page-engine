package pageengine.paint;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import pageengine.layout.BlockBox;
import pageengine.layout.Fragment;
import pageengine.style.Border;
import pageengine.style.Effects;
import pageengine.style.Sides;
import pageengine.style.Style;

/** Draws backgrounds and borders. Their edges always lie between two pixels. */
final class BoxPainter {

    enum Side {
        TOP, RIGHT, BOTTOM, LEFT
    }

    private final Graphics2D graphics;
    private final Rectangle picture;
    private final BackgroundPainter backgrounds;
    private final ShadowPainter shadows;

    /** @param picture the part of the page that can be seen */
    BoxPainter(Graphics2D graphics, Rectangle picture) {
        this.graphics = graphics;
        this.picture = picture;
        backgrounds = new BackgroundPainter(graphics, picture);
        shadows = new ShadowPainter(graphics, picture);
    }

    void paint(BlockBox box, boolean withBackground) {
        paint(outer(box), box.style(), box.style().border(), withBackground);
    }

    void paint(Fragment.Inline inline) {
        Rectangle2D box = toPixels(inline.x(), inline.y(), inline.width(), inline.height());
        paint(RoundedBox.of(box, inline.visibleCorners()), inline.style(), inline.visibleBorder(), true);
    }

    /** Fills the whole picture with the background of a box. A picture in it starts at the root element. */
    void paintCanvas(Style style, BlockBox root) {
        paintBackground(style, outer(root).inside(root.style().border(), 1).shape().getBounds(),
                RoundedBox.of(picture, Effects.Corners.SQUARE));
    }

    private static RoundedBox outer(BlockBox box) {
        return RoundedBox.of(toPixels(box.x(), box.y(), box.width(), box.height()), box.style().effects().corners());
    }

    /** The box without its border. */
    RoundedBox inside(BlockBox box) {
        return outer(box).inside(box.style().border(), 1);
    }

    /** The box without border and padding. */
    RoundedBox content(BlockBox box) {
        Sides<Double> edges = box.edges();
        RoundedBox outer = outer(box);
        Rectangle2D content = toPixels(box.x() + edges.left(), box.y() + edges.top(),
                box.width() - edges.left() - edges.right(), box.height() - edges.top() - edges.bottom());
        return outer.inside(new Sides<>(content.getMinY() - outer.y(), outer.x() + outer.width() - content.getMaxX(),
                outer.y() + outer.height() - content.getMaxY(), content.getMinX() - outer.x()));
    }

    private static Rectangle2D toPixels(double x, double y, double width, double height) {
        double left = Math.round(x);
        double top = Math.round(y);
        return new Rectangle2D.Double(left, top, Math.round(x + width) - left, Math.round(y + height) - top);
    }

    /** Fills a box with the current color. Only round corners need smooth edges. */
    void fill(RoundedBox box) {
        if (box.isRound()) {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.fill(box.shape());
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        } else {
            graphics.fill(box.shape().getBounds2D().createIntersection(picture));
        }
    }

    private void paint(RoundedBox box, Style style, Sides<Border> border, boolean withBackground) {
        List<Effects.Shadow> shadowList = style.effects().shadows().reversed();
        for (Effects.Shadow shadow : shadowList) {
            if (!shadow.inside()) {
                shadows.paintOutside(shadow, box);
            }
        }
        if (!box.shape().intersects(picture)) {
            return;
        }
        if (withBackground) {
            paintBackground(style, box.inside(border, 1).shape().getBounds(), box);
        }
        for (Effects.Shadow shadow : shadowList) {
            if (shadow.inside()) {
                shadows.paintInside(shadow, box.inside(border, 1));
            }
        }
        if (box.isRound()) {
            new RoundBorderPainter(graphics, box, border).paint();
            return;
        }
        Rectangle2D outer = box.shape().getBounds2D();
        paintSide(Side.TOP, border.top(), outer, border);
        paintSide(Side.RIGHT, border.right(), outer, border);
        paintSide(Side.BOTTOM, border.bottom(), outer, border);
        paintSide(Side.LEFT, border.left(), outer, border);
    }

    /** @param area what the size and position of a picture refer to */
    private void paintBackground(Style style, Rectangle area, RoundedBox box) {
        if (style.backgroundColor() != null) {
            graphics.setColor(Colors.of(style.backgroundColor()));
            fill(box);
        }
        if (style.backgroundImage() != null) {
            backgrounds.paint(style.backgroundImage(), area, box);
        }
    }

    private void paintSide(Side side, Border line, Rectangle2D box, Sides<Border> border) {
        if (line.width() == 0 || line.color() == null) {
            return;
        }
        graphics.setColor(Colors.of(line.color()));
        switch (line.line()) {
            case DOUBLE -> {
                double third = Math.max(1, Math.round(line.width() / 3.0)) / (double) line.width();
                graphics.fill(strip(side, box, border, 0, third));
                graphics.fill(strip(side, box, border, 1 - third, 1));
            }
            case DASHED, DOTTED -> paintDashes(side, line, box, border);
            default -> graphics.fill(strip(side, box, border, 0, 1));
        }
    }

    /**
     * The part of one side between two distances from the outer edge, where 0 is the outer and 1 the inner edge of the
     * border. Where two sides meet, the corner is divided along its diagonal.
     */
    static Shape strip(Side side, Rectangle2D box, Sides<Border> border, double from, double to) {
        Rectangle2D outer = inset(box, border, from);
        Rectangle2D inner = inset(box, border, to);
        return switch (side) {
            case TOP -> polygon(outer.getMinX(), outer.getMinY(), outer.getMaxX(), outer.getMinY(),
                    inner.getMaxX(), inner.getMinY(), inner.getMinX(), inner.getMinY());
            case RIGHT -> polygon(outer.getMaxX(), outer.getMinY(), outer.getMaxX(), outer.getMaxY(),
                    inner.getMaxX(), inner.getMaxY(), inner.getMaxX(), inner.getMinY());
            case BOTTOM -> polygon(outer.getMaxX(), outer.getMaxY(), outer.getMinX(), outer.getMaxY(),
                    inner.getMinX(), inner.getMaxY(), inner.getMaxX(), inner.getMaxY());
            case LEFT -> polygon(outer.getMinX(), outer.getMaxY(), outer.getMinX(), outer.getMinY(),
                    inner.getMinX(), inner.getMinY(), inner.getMinX(), inner.getMaxY());
        };
    }

    private static Rectangle2D inset(Rectangle2D box, Sides<Border> border, double share) {
        double left = border.left().width() * share;
        double top = border.top().width() * share;
        return new Rectangle2D.Double(box.getX() + left, box.getY() + top,
                box.getWidth() - left - border.right().width() * share,
                box.getHeight() - top - border.bottom().width() * share);
    }

    private static Shape polygon(double... coordinates) {
        Path2D path = new Path2D.Double();
        path.moveTo(coordinates[0], coordinates[1]);
        for (int i = 2; i < coordinates.length; i += 2) {
            path.lineTo(coordinates[i], coordinates[i + 1]);
        }
        path.closePath();
        return path;
    }

    private void paintDashes(Side side, Border line, Rectangle2D box, Sides<Border> border) {
        boolean horizontal = side == Side.TOP || side == Side.BOTTOM;
        double thickness = line.width();
        double across = switch (side) {
            case TOP -> box.getMinY();
            case RIGHT -> box.getMaxX() - thickness;
            case BOTTOM -> box.getMaxY() - thickness;
            case LEFT -> box.getMinX();
        };
        Shape clip = graphics.getClip();
        graphics.clip(strip(side, box, border, 0, 1));
        new DashPainter(graphics, horizontal, horizontal ? picture.getMaxX() : picture.getMaxY()).paint(
                horizontal ? box.getX() : box.getY(), horizontal ? box.getWidth() : box.getHeight(), across, thickness,
                line.line() == Border.Line.DOTTED, false);
        graphics.setClip(clip);
    }
}
