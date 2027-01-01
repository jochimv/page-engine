package pageengine.paint;

import java.awt.Color;

/** Turns the colors of styles into those of Java. */
final class Colors {

    private Colors() {
    }

    /** @param color as in {@code 0xTTRRGGBB}, where the first part is the transparency */
    static Color of(int color) {
        return new Color(color ^ 0xff000000, true);
    }
}
