package pageengine.paint;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import pageengine.layout.BlockBox;
import pageengine.layout.Content;
import pageengine.layout.Fragment;
import pageengine.layout.Line;
import pageengine.layout.Paragraph;
import pageengine.style.ListStyle;
import pageengine.style.Style;

/** Draws the boxes of a page into a picture that is as high as the page. */
public final class Painter {

    /** Higher pages are cut off. */
    public static final int MAX_HEIGHT = 16_384;

    /** Translucent boxes inside of each other each need a picture of their own. Deeper ones are drawn without one. */
    private static final int MAX_DEPTH = 20;

    /** A box that is drawn as a whole after everything else around it, and what can be seen of it. */
    private record Layer(BlockBox box, Shape clip) {
    }

    private final Rectangle picture;
    private final Graphics2D graphics;
    private final BoxPainter boxes;
    private final TextPainter texts;
    /** The box whose background fills the whole picture, or null. */
    private final BlockBox canvasBox;
    private final int depth;
    private List<Layer> layers = new ArrayList<>();

    /** @param picture the part of the page that the image shows */
    private Painter(BufferedImage image, Rectangle picture, BlockBox canvasBox, int depth) {
        this.picture = picture;
        this.canvasBox = canvasBox;
        this.depth = depth;
        graphics = image.createGraphics();
        graphics.translate(-picture.x, -picture.y);
        graphics.clip(picture);
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        boxes = new BoxPainter(graphics, picture);
        texts = new TextPainter(graphics, picture.x + picture.width, picture.y + picture.height);
    }

    /** @param root the box of the root element, or null for a page that is not displayed */
    public static BufferedImage paint(BlockBox root, int width) {
        int height = (int) Math.ceil(Math.clamp(root == null ? 0 : Extent.bottomOf(root), 1, MAX_HEIGHT));
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Painter painter = new Painter(image, new Rectangle(width, height), findCanvasBox(root), 0);
        painter.graphics.setColor(Color.WHITE);
        painter.graphics.fill(painter.picture);
        if (painter.canvasBox != null) {
            painter.boxes.paintCanvas(painter.canvasBox.style(), root);
        }
        if (root != null) {
            painter.paintLayer(root);
        }
        painter.graphics.dispose();
        return image;
    }

    /** The background of the root, or else that of the body, belongs to the whole picture and not to the box. */
    private static BlockBox findCanvasBox(BlockBox root) {
        if (root == null || hasBackground(root)) {
            return root;
        }
        for (Content content : root.contents()) {
            if (content instanceof BlockBox box && box.element().name().equals("body")) {
                return box;
            }
        }
        return null;
    }

    private static boolean hasBackground(BlockBox box) {
        return box.style().backgroundColor() != null || box.style().backgroundImage() != null;
    }

    private static boolean isLayer(BlockBox box) {
        return box.style().effects().opacity() < 1 || box.style().offset() != null;
    }

    /** Draws the box with its content, and at last the layers inside of it. */
    private void paintLayer(BlockBox box) {
        List<Layer> outerLayers = layers;
        layers = new ArrayList<>();
        paintWithContent(box);
        for (Layer layer : layers) {
            Shape clip = graphics.getClip();
            graphics.setClip(layer.clip());
            paintWithOpacity(layer.box());
            graphics.setClip(clip);
        }
        layers = outerLayers;
    }

    /** Draws a translucent box into a picture of its own first, so that its parts do not show through each other. */
    private void paintWithOpacity(BlockBox box) {
        double opacity = box.style().effects().opacity();
        if (opacity == 1 || depth == MAX_DEPTH) {
            paintLayer(box);
            return;
        }
        Rectangle area = Extent.of(box, picture).intersection(graphics.getClipBounds());
        if (opacity == 0 || area.isEmpty()) {
            return;
        }
        BufferedImage image = new BufferedImage(area.width, area.height, BufferedImage.TYPE_INT_ARGB);
        Painter painter = new Painter(image, area, canvasBox, depth + 1);
        painter.graphics.clip(graphics.getClip());
        painter.paintLayer(box);
        painter.graphics.dispose();
        graphics.setComposite(AlphaComposite.SrcOver.derive((float) opacity));
        graphics.drawImage(image, area.x, area.y, null);
        graphics.setComposite(AlphaComposite.SrcOver);
    }

    /** All text comes after all blocks, so that a block never covers the text of another one. */
    private void paintWithContent(BlockBox box) {
        forEachBlock(box, this::paintBlock, child -> layers.add(new Layer(child, graphics.getClip())));
        forEachBlock(box, this::paintLines, child -> {
        });
    }

    /** @param layerAction what to do with the layers among the blocks inside, whose content is left out */
    private void forEachBlock(BlockBox box, Consumer<BlockBox> action, Consumer<BlockBox> layerAction) {
        if (!box.hidesOverflow()) {
            action.accept(box);
            forEachChild(box, action, layerAction);
            return;
        }
        Shape clip = graphics.getClip();
        action.accept(box);
        graphics.clip(boxes.inside(box).shape());
        forEachChild(box, action, layerAction);
        graphics.setClip(clip);
    }

    private void forEachChild(BlockBox box, Consumer<BlockBox> action, Consumer<BlockBox> layerAction) {
        for (Content content : box.contents()) {
            if (content instanceof BlockBox child) {
                if (isLayer(child)) {
                    layerAction.accept(child);
                } else {
                    forEachBlock(child, action, layerAction);
                }
            }
        }
    }

    private void paintBlock(BlockBox box) {
        boxes.paint(box, box != canvasBox);
    }

    private void paintPicture(BlockBox box) {
        RoundedBox content = boxes.content(box);
        Rectangle visible = content.shape().getBounds().intersection(picture);
        if (!visible.isEmpty()) {
            Rectangle part = new Rectangle(visible.x - (int) content.x(), visible.y - (int) content.y(), visible.width,
                    visible.height);
            graphics.setPaint(new TexturePaint(PictureScaler.scale(box.picture().pixels(), (int) content.width(),
                    (int) content.height(), part), visible));
            boxes.fill(content);
        }
    }

    private void paintLines(BlockBox box) {
        if (box.marker() != null) {
            paintFragment(box.marker());
        }
        if (box.picture() != null) {
            paintPicture(box);
        }
        Shape clip = graphics.getClip();
        if (box.hidesOverflow()) {
            graphics.clip(boxes.inside(box).shape());
        }
        for (Content content : box.contents()) {
            if (content instanceof Paragraph paragraph) {
                for (Line line : paragraph.lines()) {
                    line.fragments().forEach(this::paintFragment);
                }
            }
        }
        graphics.setClip(clip);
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
            case Fragment.Text text -> {
                setInlineOpacity(text.style());
                texts.paint(text);
            }
            case Fragment.Box(BlockBox box) -> {
                if (isLayer(box)) {
                    layers.add(new Layer(box, graphics.getClip()));
                } else {
                    paintWithContent(box);
                }
            }
            case Fragment.Symbol symbol -> paintSymbol(symbol);
            case Fragment.Inline inline -> {
                setInlineOpacity(inline.style());
                boxes.paint(inline);
            }
        }
        graphics.setComposite(AlphaComposite.SrcOver);
    }

    /** The parts of a translucent inline element are drawn one by one. */
    private void setInlineOpacity(Style style) {
        graphics.setComposite(AlphaComposite.SrcOver.derive((float) style.effects().inlineOpacity()));
    }
}
