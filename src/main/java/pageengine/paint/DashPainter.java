package pageengine.paint;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;

/**
 * Draws a line of dashes or dots with equal gaps, starting and ending with a whole one.
 *
 * @param pictureEnd the size of the picture in the direction of the line; nothing is drawn outside of it
 */
record DashPainter(Graphics2D graphics, boolean horizontal, double pictureEnd) {

    /**
     * @param across where the line starts in the other direction
     * @param thickness of the line
     * @param exactSteps whether small dots are as far apart as they are wide, even if the last one ends too early then
     */
    void paint(double start, double length, double across, double thickness, boolean dots, boolean exactSteps) {
        double unit = Math.max(1, Math.round(thickness));
        // Small dots are squares of whole pixels. Circles would only be a blur.
        boolean smallDots = dots && unit <= 3;
        double dash = dots ? unit : unit * (unit < 3 ? 3 : 2);
        double wantedGap = dots ? unit : unit < 3 ? dash * 2 / 3 : dash / 2;
        double wantedGaps = (length - dash) / (dash + wantedGap);
        double gaps = length <= dash ? 0 : Math.max(1, smallDots ? Math.floor(wantedGaps) : Math.round(wantedGaps));
        double step = gaps == 0 ? dash : smallDots && exactSteps ? dash + wantedGap : (length - dash) / gaps;

        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (double i = Math.max(0, Math.floor((-start - dash) / step)); i <= gaps && start + i * step < pictureEnd; i++) {
            double position = smallDots ? Math.round(start + i * step) : start + i * step;
            double x = horizontal ? position : across;
            double y = horizontal ? across : position;
            graphics.fill(dots && !smallDots ? new Ellipse2D.Double(x, y, thickness, thickness)
                    : new Rectangle2D.Double(x, y, horizontal ? dash : thickness, horizontal ? thickness : dash));
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
    }
}
