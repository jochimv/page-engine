package pageengine.paint;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.util.List;
import pageengine.style.Border;
import pageengine.style.Sides;

/** Draws the border of a box with round corners. */
final class RoundBorderPainter {

    private final Graphics2D graphics;
    private final RoundedBox box;
    private final Sides<Border> border;

    RoundBorderPainter(Graphics2D graphics, RoundedBox box, Sides<Border> border) {
        this.graphics = graphics;
        this.box = box;
        this.border = border;
    }

    void paint() {
        List<Border> sides = List.of(border.top(), border.right(), border.bottom(), border.left());
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (sides.stream().distinct().count() == 1) {
            paintAround(border.top());
        } else {
            Shape clip = graphics.getClip();
            for (BoxPainter.Side side : BoxPainter.Side.values()) {
                graphics.clip(cornerToCorner(side));
                paintAround(sides.get(side.ordinal()));
                graphics.setClip(clip);
            }
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
    }

    /** The part of the box that belongs to one side. Where two sides meet, the line goes on behind the border. */
    private Shape cornerToCorner(BoxPainter.Side side) {
        double smallerHalf = Math.min(box.width(), box.height()) / 2;
        double widest = Math.max(1, Math.max(Math.max(border.top().width(), border.bottom().width()),
                Math.max(border.left().width(), border.right().width())));
        return BoxPainter.strip(side, box.shape().getBounds2D(), border, 0, Math.max(1, smallerHalf / widest));
    }

    /** Draws all sides in the style of this one. */
    private void paintAround(Border line) {
        if (line.width() == 0 || line.color() == null) {
            return;
        }
        graphics.setColor(Colors.of(line.color()));
        switch (line.line()) {
            case DOUBLE -> {
                graphics.fill(ring(0, 1 / 3.0));
                graphics.fill(ring(2 / 3.0, 1));
            }
            case DASHED, DOTTED -> {
                boolean dots = line.line() == Border.Line.DOTTED;
                float width = line.width();
                float[] steps = dots ? new float[] {0, 2 * width} : new float[] {2 * width, width};
                Shape clip = graphics.getClip();
                graphics.clip(ring(0, 1));
                graphics.setStroke(new BasicStroke(width, dots ? BasicStroke.CAP_ROUND : BasicStroke.CAP_BUTT,
                        BasicStroke.JOIN_MITER, 10, steps, 0));
                graphics.draw(box.inside(border, 0.5).shape());
                graphics.setClip(clip);
            }
            default -> graphics.fill(ring(0, 1));
        }
    }

    /** The space between two distances from the outer edge, where 1 is the inner edge. */
    private Shape ring(double from, double to) {
        Path2D ring = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        ring.append(box.inside(border, from).shape(), false);
        ring.append(box.inside(border, to).shape(), false);
        return ring;
    }
}
