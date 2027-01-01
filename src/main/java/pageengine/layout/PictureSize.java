package pageengine.layout;

import pageengine.image.Picture;
import pageengine.style.Dimensions;
import pageengine.style.Size;

/** Finds the size of a picture from what the page says and its own size, and keeps its proportions where it can. */
final class PictureSize {

    private PictureSize() {
    }

    /**
     * Returns the size of the content without any limits, because they are applied already.
     *
     * @param availableHeight the height that percentages refer to, or NaN; the same goes for the width
     */
    static Dimensions of(Picture picture, Dimensions wanted, double availableWidth, double availableHeight,
            double horizontalEdges, double verticalEdges) {
        Limits widths = Limits.ofWidth(wanted, availableWidth, horizontalEdges);
        Limits heights = Limits.ofHeight(wanted, availableHeight, verticalEdges);
        double ratio = (double) picture.width() / picture.height();
        double width;
        double height;
        if (widths.isGiven()) {
            width = widths.given();
            height = heights.isGiven() ? heights.given() : heights.apply(width / ratio);
        } else if (heights.isGiven()) {
            height = heights.given();
            width = widths.apply(height * ratio);
        } else {
            double scale = Math.min(1, Math.min(widths.max() / picture.width(), heights.max() / picture.height()));
            if (scale == 1) {
                scale = Math.max(1, Math.max(widths.min() / picture.width(), heights.min() / picture.height()));
            }
            width = widths.apply(picture.width() * scale);
            height = heights.apply(picture.height() * scale);
        }
        return new Dimensions(new Size.Px(width), Size.AUTO, Size.AUTO, new Size.Px(height), Size.AUTO, Size.AUTO, false);
    }
}
