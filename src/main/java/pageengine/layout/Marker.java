package pageengine.layout;

import java.util.Locale;
import pageengine.style.ListStyle;
import pageengine.style.Style;

/** The number or sign in front of a list item. */
record Marker(Style style, int number) {

    private static final int SPACE_AFTER_SYMBOL = 7;
    private static final int[] ROMAN_VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] ROMAN_DIGITS = {"m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i"};
    private static final int MAX_ROMAN = 3999;

    /** The marker as part of the first line. */
    InlineItem asItem() {
        return style.listStyle().type().isSymbol() ? new InlineItem.Symbol(style) : new InlineItem.Text(text(), style);
    }

    /** @param right where the content of the list item starts */
    Fragment placedBefore(double right, double baseline) {
        if (style.listStyle().type().isSymbol()) {
            return symbol(style, right - ascentShare(style) - SPACE_AFTER_SYMBOL, baseline);
        }
        double[] positions = style.font().positions(text());
        double width = positions[positions.length - 1];
        return new Fragment.Text(text(), style, right - width, baseline, width, 0);
    }

    /** The size and height of the signs follow from the height of the letters, in whole pixels. */
    static Fragment.Symbol symbol(Style style, double x, double baseline) {
        int ascent = style.font().ascent();
        int top = 3 * (ascent - ascentShare(style)) / 2;
        return new Fragment.Symbol(style.listStyle().type(), style.color(), x, baseline - ascent + top, symbolSize(style));
    }

    static int symbolSize(Style style) {
        return (ascentShare(style) + 1) / 2;
    }

    private static int ascentShare(Style style) {
        return style.font().ascent() * 2 / 3;
    }

    private String text() {
        return number(style.listStyle().type()) + ". ";
    }

    private String number(ListStyle.Type type) {
        return switch (type) {
            case LOWER_ALPHA, LOWER_LATIN -> number < 1 ? String.valueOf(number) : letters();
            case UPPER_ALPHA, UPPER_LATIN -> number(ListStyle.Type.LOWER_ALPHA).toUpperCase(Locale.ROOT);
            case LOWER_ROMAN -> number < 1 || number > MAX_ROMAN ? String.valueOf(number) : romanDigits();
            case UPPER_ROMAN -> number(ListStyle.Type.LOWER_ROMAN).toUpperCase(Locale.ROOT);
            default -> String.valueOf(number);
        };
    }

    /** Counts a, b, ... z, aa, ab, ... */
    private String letters() {
        StringBuilder letters = new StringBuilder();
        for (int rest = number; rest > 0; rest = (rest - 1) / 26) {
            letters.append((char) ('a' + (rest - 1) % 26));
        }
        return letters.reverse().toString();
    }

    private String romanDigits() {
        StringBuilder digits = new StringBuilder();
        int rest = number;
        for (int i = 0; i < ROMAN_VALUES.length; i++) {
            while (rest >= ROMAN_VALUES[i]) {
                digits.append(ROMAN_DIGITS[i]);
                rest -= ROMAN_VALUES[i];
            }
        }
        return digits.toString();
    }
}
