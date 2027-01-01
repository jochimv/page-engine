package pageengine.font;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.awt.font.TextAttribute;
import java.awt.geom.Point2D;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Map;

/**
 * One of the four faces of the font in this repository. All measures come from the outlines of the font and not from a
 * renderer of the system, so they are the same on every computer.
 */
public final class FontFace {

    /** At this size, one pixel is one unit of the design of the font. */
    static final int UNITS_PER_EM = 2048;

    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    /** Very long texts are measured in pieces to limit the memory that this takes. */
    private static final int PIECE_LENGTH = 4096;

    private static final FontFace REGULAR = new FontFace(false, false);
    private static final FontFace BOLD = new FontFace(true, false);
    private static final FontFace ITALIC = new FontFace(false, true);
    private static final FontFace BOLD_ITALIC = new FontFace(true, true);

    private final Font font;
    private final Font withoutLigatures;
    private final LineMetrics metrics;
    private final double xHeight;

    private FontFace(boolean bold, boolean italic) {
        try (InputStream file = openFile(bold, italic)) {
            font = Font.createFont(Font.TRUETYPE_FONT, file).deriveFont(Map.of(
                    TextAttribute.SIZE, UNITS_PER_EM,
                    TextAttribute.KERNING, TextAttribute.KERNING_ON,
                    TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (FontFormatException e) {
            throw new IllegalStateException("A font file is damaged", e);
        }
        withoutLigatures = font.deriveFont(Map.of(TextAttribute.LIGATURES, 0));
        metrics = font.getLineMetrics("", CONTEXT);
        xHeight = -font.createGlyphVector(CONTEXT, "x").getVisualBounds().getY();
    }

    public static FontFace of(boolean bold, boolean italic) {
        if (bold) {
            return italic ? BOLD_ITALIC : BOLD;
        }
        return italic ? ITALIC : REGULAR;
    }

    /** Opens the TrueType file of a face. */
    public static InputStream openFile(boolean bold, boolean italic) {
        String style = bold ? (italic ? "BoldItalic" : "Bold") : (italic ? "Italic" : "Regular");
        return FontFace.class.getResourceAsStream("LiberationSans-" + style + ".ttf");
    }

    /** The height above the baseline, in whole pixels. */
    int ascent(double fontSize) {
        return toWholePixels(metrics.getAscent(), fontSize);
    }

    /** The height below the baseline, in whole pixels. */
    int descent(double fontSize) {
        return toWholePixels(metrics.getDescent(), fontSize);
    }

    /** The height of a line if the page does not say anything else. */
    int lineHeight(double fontSize) {
        return ascent(fontSize) + descent(fontSize) + toWholePixels(metrics.getLeading(), fontSize);
    }

    private static int toWholePixels(double units, double fontSize) {
        return (int) Math.round(units * fontSize / UNITS_PER_EM);
    }

    double xHeight() {
        return xHeight;
    }

    /** Where each character starts, in units of the font, and at the end the width of the whole text. */
    double[] positions(String text, boolean ligatures) {
        double[] positions = new double[text.length() + 1];
        for (int start = 0; start < text.length(); start += PIECE_LENGTH) {
            int end = Math.min(start + PIECE_LENGTH, text.length());
            GlyphVector glyphs = glyphs(text.substring(start, end), ligatures);
            float[] glyphPositions = glyphs.getGlyphPositions(0, glyphs.getNumGlyphs() + 1, null);
            double width = glyphPositions[2 * glyphs.getNumGlyphs()];
            Arrays.fill(positions, start + 1, end + 1, Double.NaN);
            for (int glyph = glyphs.getNumGlyphs() - 1; glyph >= 0; glyph--) {
                positions[start + glyphs.getGlyphCharIndex(glyph)] = positions[start] + glyphPositions[2 * glyph];
            }
            positions[end] = positions[start] + width;
            // A character without a glyph of its own, such as the second one of a ligature, starts where the next one does.
            for (int i = end - 1; i > start; i--) {
                if (Double.isNaN(positions[i])) {
                    positions[i] = positions[i + 1];
                }
            }
        }
        return positions;
    }

    /** The shape of the text in units of the font, with the baseline at zero. */
    Shape outline(String text, boolean ligatures, double letterSpacing) {
        GlyphVector glyphs = glyphs(text, ligatures);
        if (letterSpacing != 0) {
            for (int glyph = 0; glyph < glyphs.getNumGlyphs(); glyph++) {
                Point2D position = glyphs.getGlyphPosition(glyph);
                position.setLocation(position.getX() + glyph * letterSpacing, position.getY());
                glyphs.setGlyphPosition(glyph, position);
            }
        }
        return glyphs.getOutline();
    }

    private GlyphVector glyphs(String text, boolean ligatures) {
        return (ligatures ? font : withoutLigatures).layoutGlyphVector(CONTEXT, text.toCharArray(), 0, text.length(), Font.LAYOUT_LEFT_TO_RIGHT);
    }
}
