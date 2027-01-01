package pageengine.layout;

import pageengine.style.Dimensions;
import pageengine.style.Size;

/**
 * What a page says about the width or height of the content of a box.
 *
 * @param given the size with the limits already applied, or NaN if it depends on other things
 * @param max infinite if there is no maximum
 */
record Limits(double given, double min, double max) {

    static Limits ofWidth(Dimensions dimensions, double available, double edges) {
        return of(dimensions.width(), dimensions.minWidth(), dimensions.maxWidth(), available,
                dimensions.withEdges() ? edges : 0);
    }

    /** @param available what percentages refer to, or NaN if it is not known, so that they do not count */
    static Limits ofHeight(Dimensions dimensions, double available, double edges) {
        return of(dimensions.height(), dimensions.minHeight(), dimensions.maxHeight(), available,
                dimensions.withEdges() ? edges : 0);
    }

    private static Limits of(Size size, Size min, Size max, double available, double includedEdges) {
        Limits limits = new Limits(Double.NaN, resolve(min, available, includedEdges, 0),
                resolve(max, available, includedEdges, Double.POSITIVE_INFINITY));
        double given = resolve(size, available, includedEdges, Double.NaN);
        return new Limits(limits.apply(given), limits.min, limits.max);
    }

    private static double resolve(Size size, double available, double includedEdges, double withoutSize) {
        double px = size == Size.AUTO ? Double.NaN : size.toPx(available);
        return Double.isNaN(px) ? withoutSize : Math.max(0, px - includedEdges);
    }

    boolean isGiven() {
        return !Double.isNaN(given);
    }

    /** The minimum is stronger than the maximum. */
    double apply(double size) {
        return Math.max(min, Math.min(max, size));
    }
}
