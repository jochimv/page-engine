package pageengine.style;

/** A width, height, margin or padding. Percentages and {@code auto} get their meaning in the layout. */
public sealed interface Size {

    Size AUTO = new Auto();
    Size ZERO = new Px(0);

    record Auto() implements Size {
    }

    record Px(double amount) implements Size {
    }

    record Percentage(double amount) implements Size {
    }

    /** @param allowsNegative whether the result can be below zero, or else becomes zero */
    record Sum(double px, double percentage, boolean allowsNegative) implements Size {
    }

    /** The size in pixels. An {@code auto} counts as zero. */
    default double toPx(double hundredPercent) {
        return switch (this) {
            case Auto auto -> 0;
            case Px px -> px.amount();
            case Sum sum -> {
                double px = sum.px() + sum.percentage() / 100 * hundredPercent;
                yield sum.allowsNegative() ? px : Math.max(0, px);
            }
            case Percentage percentage -> percentage.amount() / 100 * hundredPercent;
        };
    }
}
