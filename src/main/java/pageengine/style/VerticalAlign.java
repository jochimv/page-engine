package pageengine.style;

/**
 * Where an inline element is compared to the text around it.
 *
 * @param raise how far the element is moved up from the baseline, in pixels; only for {@code BASELINE}
 */
public record VerticalAlign(Position position, double raise) {

    public enum Position {
        BASELINE, SUB, SUPER, MIDDLE, TEXT_TOP, TEXT_BOTTOM, TOP, BOTTOM
    }

    static final VerticalAlign INITIAL = new VerticalAlign(Position.BASELINE, 0);
}
