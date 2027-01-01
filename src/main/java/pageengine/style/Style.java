package pageengine.style;

import java.util.List;
import pageengine.css.Variables;
import pageengine.font.FontFace;
import pageengine.font.TextFont;

/**
 * The values of all properties for one element.
 *
 * @param offset null if the element stays at its normal position
 * @param color transparency, red, green and blue as in {@code 0xTTRRGGBB}, so that an opaque color starts with 0
 * @param backgroundColor the same, or null if there is no background
 * @param backgroundImage null if there is none
 * @param content the text that replaces the content of a pseudo-element, or null if there is none
 * @param decorations those of the element itself after those of the elements around it
 */
public record Style(
        Display display,
        Offset offset,
        Dimensions dimensions,
        Sides<Size> margin,
        Sides<Size> padding,
        Sides<Border> border,
        int color,
        Integer backgroundColor,
        BackgroundImage backgroundImage,
        Effects effects,
        double fontSize,
        int fontWeight,
        boolean italic,
        LineHeight lineHeight,
        TextStyle text,
        List<Decoration> decorations,
        VerticalAlign verticalAlign,
        ListStyle listStyle,
        String content,
        Variables variables) {

    public enum Display {
        BLOCK, INLINE, INLINE_BLOCK, LIST_ITEM, NONE
    }


    private static final Border NO_BORDER = new Border(0, Border.Line.NONE, 0);

    /** What the standard sets if no rule says anything. */
    static final Style INITIAL = new Style(Display.INLINE, null, Dimensions.INITIAL,
            new Sides<>(Size.ZERO, Size.ZERO, Size.ZERO, Size.ZERO),
            new Sides<>(Size.ZERO, Size.ZERO, Size.ZERO, Size.ZERO),
            new Sides<>(NO_BORDER, NO_BORDER, NO_BORDER, NO_BORDER),
            0, null, null, Effects.INITIAL, 16, 400, false, new LineHeight.Normal(), TextStyle.INITIAL, List.of(),
            VerticalAlign.INITIAL, ListStyle.INITIAL, null, Variables.NONE);

    /** The height of a line with text in this style, in pixels. */
    public double lineHeightInPx() {
        return lineHeight.toPx(font());
    }

    public TextFont font() {
        return font(fontSize, fontWeight, italic, text.letterSpacing());
    }

    static TextFont font(double size, int weight, boolean italic, double letterSpacing) {
        return new TextFont(FontFace.of(weight >= 600, italic), size, letterSpacing);
    }
}
