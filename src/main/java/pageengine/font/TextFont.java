package pageengine.font;

import java.awt.Shape;

/**
 * A face in a certain size. All measures are in pixels.
 *
 * @param letterSpacing what is added after every character
 */
public record TextFont(FontFace face, double size, double letterSpacing) {

    public int ascent() {
        return face.ascent(size);
    }

    public int descent() {
        return face.descent(size);
    }

    /** The height of small letters such as the "x". */
    public double xHeight() {
        return face.xHeight() * scale();
    }

    /** The height of a line if the page does not say anything else. */
    public int lineHeight() {
        return face.lineHeight(size);
    }

    /** Where each character starts, and at the end the width of the whole text. */
    public double[] positions(String text) {
        double[] positions = face.positions(text, hasLigatures());
        double spacing = 0;
        for (int i = 0; i < positions.length; i++) {
            positions[i] = positions[i] * scale() + spacing;
            if (i < text.length() && !Character.isHighSurrogate(text.charAt(i))) {
                spacing += letterSpacing;
            }
        }
        return positions;
    }

    /** The shape of the text with its start and baseline at zero, in units of the font: see {@link #scale()}. */
    public Shape outline(String text) {
        return face.outline(text, hasLigatures(), letterSpacing / scale());
    }

    /** The size of a unit of the font. */
    public double scale() {
        return size / FontFace.UNITS_PER_EM;
    }

    /** Letters that are pulled apart cannot be joined. */
    private boolean hasLigatures() {
        return letterSpacing == 0;
    }
}
