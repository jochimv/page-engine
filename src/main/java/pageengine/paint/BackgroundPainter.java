package pageengine.paint;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.image.BufferedImage;
import pageengine.image.Picture;
import pageengine.style.BackgroundImage;
import pageengine.style.Size;

/** Draws the pictures behind elements, once or again and again. */
final class BackgroundPainter {

    private final Graphics2D graphics;
    private final Rectangle visibleArea;

    BackgroundPainter(Graphics2D graphics, Rectangle visibleArea) {
        this.graphics = graphics;
        this.visibleArea = visibleArea;
    }

    /**
     * @param area what the size and position of the picture refer to
     * @param box what is filled, which can be larger than the area
     */
    void paint(BackgroundImage image, Rectangle area, RoundedBox box) {
        Shape shape = box.shape();
        Rectangle tile = placeTile(image, area);
        Rectangle target = shape.getBounds().intersection(visibleArea);
        if (!image.repeatsX()) {
            target = target.intersection(new Rectangle(tile.x, target.y, tile.width, target.height));
        }
        if (!image.repeatsY()) {
            target = target.intersection(new Rectangle(target.x, tile.y, target.width, tile.height));
        }
        if (tile.isEmpty() || target.isEmpty()) {
            return;
        }
        Shape clip = graphics.getClip();
        graphics.clip(target);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        BufferedImage pixels = image.picture().pixels();
        if ((long) tile.width * tile.height <= (long) target.width * target.height) {
            fill(shape, PictureScaler.scale(pixels, tile.width, tile.height, new Rectangle(tile.width, tile.height)), tile);
        } else {
            paintLargeTiles(pixels, tile, target, shape);
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        graphics.setClip(clip);
    }

    /** Only makes the parts that can be seen. */
    private void paintLargeTiles(BufferedImage pixels, Rectangle tile, Rectangle target, Shape shape) {
        int firstX = tile.x + Math.floorDiv(target.x - tile.x, tile.width) * tile.width;
        int firstY = tile.y + Math.floorDiv(target.y - tile.y, tile.height) * tile.height;
        for (long y = firstY; y < target.y + target.height; y += tile.height) {
            for (long x = firstX; x < target.x + target.width; x += tile.width) {
                Rectangle part = new Rectangle((int) x, (int) y, tile.width, tile.height).intersection(target);
                Rectangle source = new Rectangle(part.x - (int) x, part.y - (int) y, part.width, part.height);
                Shape clip = graphics.getClip();
                graphics.clip(part);
                fill(shape, PictureScaler.scale(pixels, tile.width, tile.height, source), part);
                graphics.setClip(clip);
            }
        }
    }

    private void fill(Shape shape, BufferedImage picture, Rectangle place) {
        graphics.setPaint(new TexturePaint(picture, place));
        graphics.fill(shape);
    }

    private static Rectangle placeTile(BackgroundImage image, Rectangle area) {
        Picture picture = image.picture();
        double ratio = (double) picture.width() / picture.height();
        double width;
        double height;
        if (image.fit() != BackgroundImage.Fit.NONE) {
            boolean fullWidth = area.width > area.height * ratio == (image.fit() == BackgroundImage.Fit.COVER);
            width = fullWidth ? area.width : area.height * ratio;
            height = fullWidth ? area.width / ratio : area.height;
        } else {
            boolean autoWidth = image.width() == Size.AUTO;
            boolean autoHeight = image.height() == Size.AUTO;
            height = autoHeight ? picture.height() : image.height().toPx(area.height);
            width = !autoWidth ? image.width().toPx(area.width) : autoHeight ? picture.width() : height * ratio;
            height = autoHeight && !autoWidth ? width / ratio : height;
        }
        int tileWidth = toPixels(width);
        int tileHeight = toPixels(height);
        return new Rectangle(area.x + (int) Math.round(image.x().toPx(area.width - tileWidth)),
                area.y + (int) Math.round(image.y().toPx(area.height - tileHeight)), tileWidth, tileHeight);
    }

    /** At least one pixel, unless there is nothing at all. */
    private static int toPixels(double size) {
        return size <= 0 ? 0 : (int) Math.max(1, Math.round(size));
    }
}
