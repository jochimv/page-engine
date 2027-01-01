package pageengine.paint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import pageengine.style.Effects;

/** Draws the shadows around and inside of boxes. */
final class ShadowPainter {

    private final Graphics2D graphics;
    private final Rectangle visibleArea;

    ShadowPainter(Graphics2D graphics, Rectangle visibleArea) {
        this.graphics = graphics;
        this.visibleArea = visibleArea;
    }

    /** The shadow does not show through the box, even if the box is translucent. */
    void paintOutside(Effects.Shadow shadow, RoundedBox box) {
        RoundedBox grown = box.grownBy(shadow.spread(), shadow.x(), shadow.y());
        if (shadow.color() == null || grown.width() == 0 || grown.height() == 0) {
            return;
        }
        Rectangle area = grown.shape().getBounds();
        int reach = Blur.ofRadius(shadow.blur()).reach();
        area.grow(reach, reach);
        paint(shadow, area.intersection(visibleArea), grown.shape(), box.shape(), false);
    }

    /** @param box the inner edge of the border */
    void paintInside(Effects.Shadow shadow, RoundedBox box) {
        if (shadow.color() != null) {
            RoundedBox hole = box.grownBy(-shadow.spread(), shadow.x(), shadow.y());
            paint(shadow, box.shape().getBounds().intersection(visibleArea), hole.shape(), box.shape(), true);
        }
    }

    /**
     * @param blurred the shape of the shadow or, inside of a box, of the hole in the shadow
     * @param box the shadow only shows outside or only inside of it
     */
    private void paint(Effects.Shadow shadow, Rectangle area, Shape blurred, Shape box, boolean inside) {
        if (area.isEmpty()) {
            return;
        }
        Blur blur = Blur.ofRadius(shadow.blur());
        Rectangle larger = new Rectangle(area);
        larger.grow(blur.reach(), blur.reach());
        float[] strength = coverage(blurred, larger);
        blur.apply(strength, larger.width, larger.height);
        float[] boxCoverage = coverage(box, area);

        Color color = Colors.of(shadow.color());
        int rgb = color.getRGB() & 0xffffff;
        BufferedImage image = new BufferedImage(area.width, area.height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < area.height; y++) {
            for (int x = 0; x < area.width; x++) {
                float shape = strength[(y + blur.reach()) * larger.width + x + blur.reach()];
                float cover = boxCoverage[y * area.width + x];
                float alpha = inside ? (1 - shape) * cover : shape * (1 - cover);
                image.setRGB(x, y, Math.round(Math.clamp(alpha, 0f, 1f) * color.getAlpha()) << 24 | rgb);
            }
        }
        graphics.drawImage(image, area.x, area.y, null);
    }

    /** How much of every pixel lies in the shape, from 0 to 1. */
    private static float[] coverage(Shape shape, Rectangle area) {
        BufferedImage image = new BufferedImage(area.width, area.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D canvas = image.createGraphics();
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        canvas.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        canvas.translate(-area.x, -area.y);
        canvas.setColor(Color.BLACK);
        canvas.fill(shape);
        canvas.dispose();
        int[] pixels = image.getRGB(0, 0, area.width, area.height, null, 0, area.width);
        float[] coverage = new float[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            coverage[i] = (pixels[i] >>> 24) / 255f;
        }
        return coverage;
    }
}
