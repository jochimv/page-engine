package pageengine.paint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import pageengine.font.FontFace;
import pageengine.layout.Fragment;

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
        graphics.setColor(new Color(text.style().color()));
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        FontFace face = FontFace.of(text.style().bold(), text.style().italic());
        double scale = fontSize / FontFace.UNITS_PER_EM;
        double[] positions = face.positions(text.text());
        // Spaces have no outline, so the words between them can be drawn one by one, and words outside the picture not at all.
        int spaces = 0;
        int start = 0;
        for (int i = 0; i <= text.text().length(); i++) {
            if (i == text.text().length() || isSpace(text.text().charAt(i))) {
                double offset = text.x() + spaces * text.extraPerSpace();
                paintWord(text.text(), start, i, positions, face,
                        new AffineTransform(scale, 0, 0, scale, offset, baseline));
                start = i + 1;
                spaces++;
            }
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
    }

    private static boolean isSpace(char c) {
        return c == ' ' || c == '\u00A0';
    }

    /** @param toPicture from units of the font, with zero at the start of the text, to pixels */
    private void paintWord(String text, int from, int to, double[] positions, FontFace face, AffineTransform toPicture) {
        int first = from;
        int end = to;
        double em = FontFace.UNITS_PER_EM;
        double leftOfPicture = -toPicture.getTranslateX() / toPicture.getScaleX() - 2 * em;
        double rightOfPicture = (pictureWidth - toPicture.getTranslateX()) / toPicture.getScaleX() + em;
        while (first < end && positions[first + 1] < leftOfPicture) {
            first++;
        }
        while (end > first && positions[end - 1] > rightOfPicture) {
            end--;
        }
        if (first < end) {
            toPicture.translate(positions[first], 0);
            graphics.fill(toPicture.createTransformedShape(face.outline(text.substring(first, end))));
        }
    }
}
