package pageengine.paint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import pageengine.layout.BlockBox;
import pageengine.layout.Content;
import pageengine.layout.Fragment;
import pageengine.layout.Line;
import pageengine.layout.Paragraph;
import pageengine.style.ListStyle;
import pageengine.style.Sides;

/** Draws the boxes of a page into a picture that is as high as the page. */
public final class Painter {

    /** Higher pages are cut off. */
    public static final int MAX_HEIGHT = 16_384;

    private final BlockBox root;
    private final Rectangle picture;
    private final Graphics2D graphics;
    private final BoxPainter boxes;
    private final TextPainter texts;
    /** The box whose background fills the whole picture, or null. */
    private final BlockBox canvasBox;

    private Painter(BlockBox root, BufferedImage image) {
        this.root = root;
        picture = new Rectangle(image.getWidth(), image.getHeight());
        graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        boxes = new BoxPainter(graphics, image.getWidth(), image.getHeight());
        texts = new TextPainter(graphics, image.getWidth(), image.getHeight());
        canvasBox = findCanvasBox(root);
    }

    /** @param root the box of the root element, or null for a page that is not displayed */
    public static BufferedImage paint(BlockBox root, int width) {
        int height = (int) Math.ceil(Math.clamp(root == null ? 0 : bottom(root), 1, MAX_HEIGHT));
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Painter painter = new Painter(root, image);
        painter.paint(width, height);
        painter.graphics.dispose();
        return image;
    }

    /** The lowest point of the box and everything in it. */
    private static double bottom(BlockBox box) {
        double bottom = box.y() + box.height();
        for (Content content : box.contents()) {
            bottom = Math.max(bottom, switch (content) {
                case BlockBox child -> bottom(child);
                case Paragraph paragraph -> paragraph.lines().stream().mapToDouble(Painter::bottom).max().orElse(0);
            });
        }
        return bottom;
    }

    private static double bottom(Line line) {
        return line.fragments().stream().mapToDouble(fragment -> fragment instanceof Fragment.Box(BlockBox box)
                ? bottom(box) : 0).reduce(line.y() + line.height(), Math::max);
    }

    /** The background of the root, or else that of the body, belongs to the whole picture and not to the box. */
    private static BlockBox findCanvasBox(BlockBox root) {
        if (root == null || root.style().backgroundColor() != null) {
            return root;
        }
        for (Content content : root.contents()) {
            if (content instanceof BlockBox box && box.element().name().equals("body")) {
                return box;
            }
        }
        return null;
    }

    private void paint(int width, int height) {
        Integer background = canvasBox == null ? null : canvasBox.style().backgroundColor();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        if (background != null) {
            graphics.setColor(Colors.of(background));
            graphics.fillRect(0, 0, width, height);
        }
        if (root != null) {
            paintWithContent(root);
        }
    }

    /** All text comes after all blocks, so that a block never covers the text of another one. */
    private void paintWithContent(BlockBox box) {
        forEachBlock(box, this::paintBlock);
        forEachBlock(box, this::paintLines);
    }

    private static void forEachBlock(BlockBox box, Consumer<BlockBox> action) {
        action.accept(box);
        for (Content content : box.contents()) {
            if (content instanceof BlockBox child) {
                forEachBlock(child, action);
            }
        }
    }

    private void paintBlock(BlockBox box) {
        Integer background = box == canvasBox ? null : box.style().backgroundColor();
        boxes.paint(box.x(), box.y(), box.width(), box.height(), background, box.style().border());
    }

    private void paintPicture(BlockBox box) {
        Sides<Double> edges = box.edges();
        int left = (int) Math.round(box.x() + edges.left());
        int top = (int) Math.round(box.y() + edges.top());
        int right = (int) Math.round(box.x() + box.width() - edges.right());
        int bottom = (int) Math.round(box.y() + box.height() - edges.bottom());
        Rectangle area = new Rectangle(left, top, right - left, bottom - top);
        Rectangle visible = area.intersection(picture);
        if (!visible.isEmpty()) {
            Rectangle part = new Rectangle(visible.x - left, visible.y - top, visible.width, visible.height);
            graphics.drawImage(PictureScaler.scale(box.picture().pixels(), area.width, area.height, part),
                    visible.x, visible.y, null);
        }
    }

    private void paintLines(BlockBox box) {
        if (box.marker() != null) {
            paintFragment(box.marker());
        }
        if (box.picture() != null) {
            paintPicture(box);
        }
        for (Content content : box.contents()) {
            if (content instanceof Paragraph paragraph) {
                for (Line line : paragraph.lines()) {
                    line.fragments().forEach(this::paintFragment);
                }
            }
        }
    }

    private void paintSymbol(Fragment.Symbol symbol) {
        double x = symbol.x();
        double y = symbol.y();
        double size = symbol.size();
        graphics.setColor(Colors.of(symbol.color()));
        if (symbol.type() == ListStyle.Type.SQUARE) {
            graphics.fill(new Rectangle2D.Double(Math.round(x), Math.round(y), size, size));
            return;
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (symbol.type() == ListStyle.Type.DISC) {
            graphics.fill(new Ellipse2D.Double(x, y, size, size));
        } else {
            graphics.draw(new Ellipse2D.Double(x, y, size, size));
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
    }

    private void paintFragment(Fragment fragment) {
        switch (fragment) {
            case Fragment.Text text -> texts.paint(text);
            case Fragment.Box(BlockBox box) -> paintWithContent(box);
            case Fragment.Symbol symbol -> paintSymbol(symbol);
            case Fragment.Inline inline -> boxes.paint(inline.x(), inline.y(), inline.width(), inline.height(),
                    inline.style().backgroundColor(), inline.visibleBorder());
        }
    }
}
