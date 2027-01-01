package pageengine.paint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.List;
import pageengine.font.TextFont;
import pageengine.layout.Fragment;
import pageengine.style.Decoration;

/** Draws text by filling the outlines of its letters. */
final class TextPainter {

    private final Graphics2D graphics;
    private final int pictureWidth;
    private final int pictureHeight;

    TextPainter(Graphics2D graphics, int pictureWidth, int pictureHeight) {
        this.graphics = graphics;
        this.pictureWidth = pictureWidth;
        this.pictureHeight = pictureHeight;
    }

    void paint(Fragment.Text text) {
        double fontSize = text.style().fontSize();
        double baseline = Math.round(text.baseline());
        if (fontSize == 0 || baseline + fontSize < 0 || baseline - 2 * fontSize > pictureHeight) {
            return;
        }
        List<Shape> words = outlines(text, baseline);
        paintDecorations(text, words, false);
        graphics.setColor(new Color(text.style().color()));
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        words.forEach(graphics::fill);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        paintDecorations(text, words, true);
    }

    /**
     * The shapes of all words that can be seen. Spaces have no shape, so the words between them can be drawn one by one, and
     * words outside the picture not at all.
     */
    private List<Shape> outlines(Fragment.Text text, double baseline) {
        List<Shape> words = new ArrayList<>();
        TextFont font = text.style().font();
        double[] positions = font.positions(text.text());
        int spaces = 0;
        int start = 0;
        for (int i = 0; i <= text.text().length(); i++) {
            if (i == text.text().length() || isSpace(text.text().charAt(i))) {
                addWord(words, text.text(), start, i, positions, font, text.x() + spaces * text.extraPerSpace(), baseline);
                start = i + 1;
                spaces++;
            }
        }
        return words;
    }

    private static boolean isSpace(char c) {
        return c == ' ' || c == '\u00A0';
    }

    private void addWord(List<Shape> words, String text, int from, int to, double[] positions, TextFont font, double x,
            double baseline) {
        int first = from;
        int end = to;
        while (first < end && x + positions[first + 1] < -2 * font.size()) {
            first++;
        }
        while (end > first && x + positions[end - 1] > pictureWidth + font.size()) {
            end--;
        }
        if (first < end) {
            AffineTransform toPicture =
                    new AffineTransform(font.scale(), 0, 0, font.scale(), x + positions[first], baseline);
            words.add(toPicture.createTransformedShape(font.outline(text.substring(first, end))));
        }
    }

    /** @param above whether to draw the lines that cover the text, or else those that lie below it */
    private void paintDecorations(Fragment.Text text, List<Shape> words, boolean above) {
        for (Decoration decoration : text.style().decorations()) {
            if (above == (decoration.position() == Decoration.Position.LINE_THROUGH) && decoration.color() != null) {
                new DecorationPainter(graphics, pictureWidth).paint(text, decoration, words);
            }
        }
    }
}
