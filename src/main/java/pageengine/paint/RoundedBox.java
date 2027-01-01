package pageengine.paint;

import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import pageengine.style.Border;
import pageengine.style.Effects;
import pageengine.style.Sides;

/**
 * A rectangle with four round corners, each of them a quarter of an ellipse.
 *
 * @param radiusX the horizontal radiuses from the top left corner clockwise
 * @param radiusY the vertical ones
 */
record RoundedBox(double x, double y, double width, double height, double[] radiusX, double[] radiusY) {

    /** Where the control points of a curve have to be to make it look like a quarter of a circle. */
    private static final double CURVE = 0.5522847498;

    static RoundedBox of(Rectangle2D box, Effects.Corners corners) {
        double width = box.getWidth();
        double height = box.getHeight();
        Effects.Radius[] radiuses = {corners.topLeft(), corners.topRight(), corners.bottomRight(), corners.bottomLeft()};
        double[] radiusX = new double[4];
        double[] radiusY = new double[4];
        for (int i = 0; i < 4; i++) {
            radiusX[i] = radiuses[i].x().toPx(width);
            radiusY[i] = radiuses[i].y().toPx(height);
        }
        // Corners that are too large for a side all become smaller together.
        double scale = Math.min(Math.min(fit(width, radiusX[0], radiusX[1]), fit(width, radiusX[2], radiusX[3])),
                Math.min(fit(height, radiusY[0], radiusY[3]), fit(height, radiusY[1], radiusY[2])));
        for (int i = 0; i < 4; i++) {
            radiusX[i] *= scale;
            radiusY[i] *= scale;
        }
        return new RoundedBox(box.getX(), box.getY(), width, height, radiusX, radiusY);
    }

    private static double fit(double length, double first, double second) {
        return first + second > length ? length / (first + second) : 1;
    }

    /** The box without a part of its border. */
    RoundedBox inside(Sides<Border> border, double share) {
        return inside(new Sides<>(border.top().width() * share, border.right().width() * share,
                border.bottom().width() * share, border.left().width() * share));
    }

    RoundedBox inside(Sides<Double> edges) {
        double[] left = {edges.left(), edges.right(), edges.right(), edges.left()};
        double[] top = {edges.top(), edges.top(), edges.bottom(), edges.bottom()};
        double[] newX = new double[4];
        double[] newY = new double[4];
        for (int i = 0; i < 4; i++) {
            newX[i] = Math.max(0, radiusX[i] - left[i]);
            newY[i] = Math.max(0, radiusY[i] - top[i]);
        }
        return new RoundedBox(x + edges.left(), y + edges.top(), Math.max(0, width - edges.left() - edges.right()),
                Math.max(0, height - edges.top() - edges.bottom()), newX, newY);
    }

    /** A larger or smaller box for a shadow. Sharp corners stay sharp. */
    RoundedBox grownBy(double distance, double moveX, double moveY) {
        double[] newX = new double[4];
        double[] newY = new double[4];
        for (int i = 0; i < 4; i++) {
            newX[i] = grow(radiusX[i], distance);
            newY[i] = grow(radiusY[i], distance);
        }
        return new RoundedBox(x - distance + moveX, y - distance + moveY, Math.max(0, width + 2 * distance),
                Math.max(0, height + 2 * distance), newX, newY);
    }

    /** As the standard describes it, small corners grow less so that they do not suddenly become round. */
    private static double grow(double radius, double distance) {
        double share = radius < distance ? 1 + Math.pow(radius / distance - 1, 3) : 1;
        return Math.max(0, radius + distance * share);
    }

    boolean isRound() {
        for (int i = 0; i < 4; i++) {
            if (radiusX[i] > 0 && radiusY[i] > 0) {
                return true;
            }
        }
        return false;
    }

    Shape shape() {
        if (!isRound()) {
            return new Rectangle2D.Double(x, y, width, height);
        }
        double right = x + width;
        double bottom = y + height;
        double rest = 1 - CURVE;
        Path2D path = new Path2D.Double();
        path.moveTo(x + radiusX[0], y);
        path.lineTo(right - radiusX[1], y);
        path.curveTo(right - radiusX[1] * rest, y, right, y + radiusY[1] * rest, right, y + radiusY[1]);
        path.lineTo(right, bottom - radiusY[2]);
        path.curveTo(right, bottom - radiusY[2] * rest, right - radiusX[2] * rest, bottom, right - radiusX[2], bottom);
        path.lineTo(x + radiusX[3], bottom);
        path.curveTo(x + radiusX[3] * rest, bottom, x, bottom - radiusY[3] * rest, x, bottom - radiusY[3]);
        path.lineTo(x, y + radiusY[0]);
        path.curveTo(x, y + radiusY[0] * rest, x + radiusX[0] * rest, y, x + radiusX[0], y);
        path.closePath();
        return path;
    }
}
