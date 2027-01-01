package pageengine.style;

/**
 * One side of a border.
 *
 * @param width zero if the line is not visible
 * @param color red, green and blue as in {@code 0xRRGGBB}, or null for a transparent border
 */
public record Border(int width, Line line, Integer color) {

    public enum Line {
        NONE, HIDDEN, DOTTED, DASHED, SOLID, DOUBLE, GROOVE, RIDGE, INSET, OUTSET
    }
}
