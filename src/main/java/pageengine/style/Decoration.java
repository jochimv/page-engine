package pageengine.style;

import pageengine.font.TextFont;

/**
 * A line along a text. It looks the same for all text inside of the element that asks for it.
 *
 * @param color red, green and blue as in {@code 0xRRGGBB}, or null for a transparent line
 * @param font the font of the element that asks for it, which decides how thick it is
 */
public record Decoration(Position position, Line line, Integer color, TextFont font) {

    public enum Position {
        UNDERLINE, OVERLINE, LINE_THROUGH
    }

    public enum Line {
        SOLID, DOUBLE, DOTTED, DASHED
    }
}
