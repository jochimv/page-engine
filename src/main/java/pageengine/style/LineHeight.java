package pageengine.style;

public sealed interface LineHeight {

    /** As high as the font wants it. */
    record Normal() implements LineHeight {
    }

    /** A multiple of the font size of the element that uses it, not of the one that sets it. */
    record Factor(double factor) implements LineHeight {
    }

    record Px(double amount) implements LineHeight {
    }
}
