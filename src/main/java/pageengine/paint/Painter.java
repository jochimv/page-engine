package pageengine.paint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import pageengine.layout.BlockBox;
import pageengine.layout.Content;
import pageengine.layout.Fragment;
import pageengine.layout.Line;
import pageengine.layout.Paragraph;

/** Draws the boxes of a page into a picture that is as high as the page. */
public final class Painter {

    /** Higher pages are cut off. */
    public static final int MAX_HEIGHT = 16_384;

    private final BlockBox root;
    private final Graphics2D graphics;
    private final BoxPainter boxes;
    private final TextPainter texts;
    /** The box whose background fills the whole picture, or null. */
    private final BlockBox canvasBox;

    private Painter(BlockBox root, BufferedImage image) {
        this.root = root;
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
                case Paragraph paragraph -> paragraph.lines().stream()
                        .mapToDouble(line -> line.y() + line.height()).max().orElse(0);
            });
        }
        return bottom;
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
        graphics.setColor(background == null ? Color.WHITE : new Color(background));
        graphics.fillRect(0, 0, width, height);
        if (root != null) {
            // All text comes after all blocks, so that a block never covers the text of another one.
            forEachBlock(root, this::paintBlock);
            forEachBlock(root, this::paintLines);
        }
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

    private void paintLines(BlockBox box) {
        for (Content content : box.contents()) {
            if (content instanceof Paragraph paragraph) {
                for (Line line : paragraph.lines()) {
                    line.fragments().forEach(this::paintFragment);
                }
            }
        }
    }

    private void paintFragment(Fragment fragment) {
        switch (fragment) {
            case Fragment.Text text -> texts.paint(text);
            case Fragment.Inline inline -> boxes.paint(inline.x(), inline.y(), inline.width(), inline.height(),
                    inline.style().backgroundColor(), inline.visibleBorder());
        }
    }
}
