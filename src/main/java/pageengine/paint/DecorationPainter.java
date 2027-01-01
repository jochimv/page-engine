package pageengine.paint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import pageengine.layout.Fragment;
import pageengine.style.Decoration;

/** Draws underlines and the other lines along a text. Under- and overlines have gaps where letters cross them. */
final class DecorationPainter {

    private static final double CURVE_PRECISION = 0.1;

    private final Graphics2D graphics;
    private final int pictureWidth;

    DecorationPainter(Graphics2D graphics, int pictureWidth) {
        this.graphics = graphics;
        this.pictureWidth = pictureWidth;
    }

    /** @param words the outlines of the letters in the picture */
    void paint(Fragment.Text text, Decoration decoration, List<Shape> words) {
        double exactThickness = Math.max(1, decoration.font().size() / 10);
        double thickness = Math.floor(exactThickness);
        double baseline = Math.round(text.baseline());
        double top = baseline - text.style().font().ascent();
        double y = switch (decoration.position()) {
            case UNDERLINE -> baseline + Math.ceil(exactThickness / 2);
            case OVERLINE -> top - thickness;
            case LINE_THROUGH -> Math.round(top + decoration.font().ascent() * 2 / 3.0 - exactThickness / 2);
        };
        double secondLine = 0;
        if (decoration.line() == Decoration.Line.DOUBLE) {
            secondLine = Math.round(exactThickness + 1) * (decoration.position() == Decoration.Position.OVERLINE ? -1 : 1);
        }

        graphics.setColor(new Color(decoration.color()));
        Shape clip = graphics.getClip();
        double bandTop = Math.min(y, y + secondLine);
        double bandBottom = Math.max(y, y + secondLine) + thickness;
        List<Crossing> crossings = decoration.position() == Decoration.Position.LINE_THROUGH ? List.of()
                : crossings(words, bandTop, bandBottom);
        double start = Math.max(0, text.x());
        double end = Math.min(pictureWidth, text.x() + text.width());
        for (Crossing crossing : crossings) {
            paintPart(text, decoration, y, secondLine, start, crossing.left() - thickness);
            graphics.setClip(clip);
            start = Math.max(start, crossing.right() + thickness);
        }
        paintPart(text, decoration, y, secondLine, start, end);
        graphics.setClip(clip);
    }

    private void paintPart(Fragment.Text text, Decoration decoration, double y, double secondLine, double from, double to) {
        if (to <= from) {
            return;
        }
        double exactThickness = Math.max(1, decoration.font().size() / 10);
        double thickness = Math.floor(exactThickness);
        switch (decoration.line()) {
            case SOLID -> graphics.fill(new Rectangle2D.Double(from, y, to - from, thickness));
            case DOUBLE -> {
                graphics.fill(new Rectangle2D.Double(from, y, to - from, thickness));
                graphics.fill(new Rectangle2D.Double(from, y + secondLine, to - from, thickness));
            }
            case DOTTED, DASHED -> {
                graphics.clip(new Rectangle2D.Double(from, y - thickness, to - from, 3 * thickness));
                double middle = y + Math.floor(exactThickness / 2) + Math.round(exactThickness) % 2 / 2.0;
                new DashPainter(graphics, true, pictureWidth).paint(text.x(), text.width(), middle - exactThickness / 2,
                        exactThickness, decoration.line() == Decoration.Line.DOTTED, true);
            }
        }
    }

    private record Crossing(double left, double right) {
    }

    /** Finds where letters cross a horizontal band, from left to right. */
    private static List<Crossing> crossings(List<Shape> words, double top, double bottom) {
        List<Crossing> crossings = new ArrayList<>();
        for (Shape word : words) {
            if (word.getBounds2D().getMaxY() <= top || word.getBounds2D().getMinY() >= bottom) {
                continue;
            }
            double[] point = new double[6];
            double x = 0;
            double y = 0;
            double left = Double.POSITIVE_INFINITY;
            double right = Double.NEGATIVE_INFINITY;
            // Every part of an outline is one closed line.
            for (PathIterator path = word.getPathIterator(null, CURVE_PRECISION); !path.isDone(); path.next()) {
                int type = path.currentSegment(point);
                if (type == PathIterator.SEG_LINETO) {
                    Line2D line = new Line2D.Double(x, y, point[0], point[1]);
                    if (Math.max(y, point[1]) > top && Math.min(y, point[1]) < bottom) {
                        double from = xAt(line, Math.clamp(y, top, bottom));
                        double to = xAt(line, Math.clamp(point[1], top, bottom));
                        left = Math.min(left, Math.min(from, to));
                        right = Math.max(right, Math.max(from, to));
                    }
                } else if (type == PathIterator.SEG_CLOSE && left <= right) {
                    crossings.add(new Crossing(left, right));
                    left = Double.POSITIVE_INFINITY;
                    right = Double.NEGATIVE_INFINITY;
                }
                x = point[0];
                y = point[1];
            }
        }
        crossings.sort(Comparator.comparingDouble(Crossing::left));
        return crossings;
    }

    private static double xAt(Line2D line, double y) {
        double height = line.getY2() - line.getY1();
        return height == 0 ? line.getX2() : line.getX1() + (y - line.getY1()) / height * (line.getX2() - line.getX1());
    }
}
