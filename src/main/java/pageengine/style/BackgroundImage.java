package pageengine.style;

import pageengine.image.Picture;

/**
 * A picture behind an element.
 *
 * @param x where the picture is; a percentage is a share of the space that the picture leaves free
 * @param fit whether the picture gets the size of the element instead of the given one
 */
public record BackgroundImage(Picture picture, boolean repeatsX, boolean repeatsY, Size x, Size y, Fit fit, Size width,
        Size height) {

    public enum Fit {
        /** The size is given by width and height. */
        NONE,
        /** As small as possible without leaving a part of the element free. */
        COVER,
        /** As large as possible without being cut off. */
        CONTAIN
    }
}
