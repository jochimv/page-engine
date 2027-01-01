package pageengine.style;

/**
 * The values of all properties for one element.
 *
 * @param color red, green and blue as in {@code 0xRRGGBB}
 * @param backgroundColor the same, or null if there is no background
 */
public record Style(
        Display display,
        Size width,
        Size height,
        Sides<Size> margin,
        Sides<Size> padding,
        Sides<Border> border,
        int color,
        Integer backgroundColor,
        double fontSize,
        int fontWeight,
        boolean italic,
        LineHeight lineHeight,
        TextAlign textAlign) {

    public enum Display {
        BLOCK, INLINE, NONE
    }

    public enum TextAlign {
        LEFT, RIGHT, CENTER, JUSTIFY
    }

    private static final Border NO_BORDER = new Border(0, Border.Line.NONE, 0);

    /** What the standard sets if no rule says anything. */
    static final Style INITIAL = new Style(Display.INLINE, Size.AUTO, Size.AUTO,
            new Sides<>(Size.ZERO, Size.ZERO, Size.ZERO, Size.ZERO),
            new Sides<>(Size.ZERO, Size.ZERO, Size.ZERO, Size.ZERO),
            new Sides<>(NO_BORDER, NO_BORDER, NO_BORDER, NO_BORDER),
            0, null, 16, 400, false, new LineHeight.Normal(), TextAlign.LEFT);

    public boolean bold() {
        return fontWeight >= 600;
    }
}
