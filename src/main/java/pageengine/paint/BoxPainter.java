package pageengine.paint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import pageengine.style.Border;
import pageengine.style.Sides;

/** Draws backgrounds and borders. Their edges always lie between two pixels. */
final class BoxPainter {

    private enum Side {
        TOP, RIGHT, BOTTOM, LEFT
    }

    private final Graphics2D graphics;
    private final Rectangle2D picture;

    BoxPainter(Graphics2D graphics, int width, int height) {
        this.graphics = graphics;
        picture = new Rectangle2D.Double(0, 0, width, height);
    }

    void paint(double x, double y, double width, double height, Integer background, Sides<Border> border) {
        double left = Math.round(x);
        double top = Math.round(y);
        Rectangle2D box = new Rectangle2D.Double(left, top, Math.round(x + width) - left, Math.round(y + height) - top);
        if (!box.intersects(picture)) {
            return;
        }
        if (background != null) {
            graphics.setColor(new Color(background));
            graphics.fill(box.createIntersection(picture));
        }
        paintSide(Side.TOP, border.top(), box, border);
        paintSide(Side.RIGHT, border.right(), box, border);
        paintSide(Side.BOTTOM, border.bottom(), box, border);
        paintSide(Side.LEFT, border.left(), box, border);
    }

    private void paintSide(Side side, Border line, Rectangle2D box, Sides<Border> border) {
        if (line.width() == 0 || line.color() == null) {
            return;
        }
        graphics.setColor(new Color(line.color()));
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
    private static Shape strip(Side side, Rectangle2D box, Sides<Border> border, double from, double to) {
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
