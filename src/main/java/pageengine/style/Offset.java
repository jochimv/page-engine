package pageengine.style;

/** How far {@code position: relative} moves an element, given as the distance to a side of its normal position. */
public record Offset(Size top, Size right, Size bottom, Size left) {

    /** The distance to the right. The left side is stronger if both are given. */
    public double x(double availableWidth) {
        return distance(left, right, availableWidth);
    }

    /** @param availableHeight the height that percentages refer to, or NaN if it is not known, so that they do not count */
    public double y(double availableHeight) {
        return distance(top, bottom, availableHeight);
    }

    private static double distance(Size start, Size end, double available) {
        double fromStart = start == Size.AUTO ? Double.NaN : start.toPx(available);
        double fromEnd = end == Size.AUTO ? Double.NaN : end.toPx(available);
        return !Double.isNaN(fromStart) ? fromStart : !Double.isNaN(fromEnd) ? -fromEnd : 0;
    }
}
