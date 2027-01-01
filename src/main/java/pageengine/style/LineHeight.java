package pageengine.style;

import pageengine.font.TextFont;

public sealed interface LineHeight {

    /** As high as the font wants it. */
    record Normal() implements LineHeight {
    }

    /** A multiple of the font size of the element that uses it, not of the one that sets it. */
    record Factor(double factor) implements LineHeight {
    }

    record Px(double amount) implements LineHeight {
    }

    default double toPx(TextFont font) {
        return switch (this) {
            case Normal normal -> font.lineHeight();
            case Factor factor -> factor.factor() * font.size();
            case Px px -> px.amount();
        };
    }
}
