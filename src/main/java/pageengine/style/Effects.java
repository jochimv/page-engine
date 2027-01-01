package pageengine.style;

import java.util.List;

/**
 * Properties that change how a box looks, but hardly where it is.
 *
 * @param shadows the first one lies on top
 * @param opacity from 0, which is invisible, to 1
 * @param inlineOpacity for inline elements the opacity together with that of the inline elements around them, otherwise 1
 * @param hidesOverflow whether content outside of the box is cut off
 */
public record Effects(Corners corners, List<Shadow> shadows, double opacity, double inlineOpacity, boolean hidesOverflow) {

    static final Effects INITIAL = new Effects(Corners.SQUARE, List.of(), 1, 1, false);

    /** The radiuses of the four corners. */
    public record Corners(Radius topLeft, Radius topRight, Radius bottomRight, Radius bottomLeft) {

        private static final Radius NONE = new Radius(Size.ZERO, Size.ZERO);

        public static final Corners SQUARE = new Corners(NONE, NONE, NONE, NONE);

        /** Without the corners on the left or right, for elements that go on in another line. */
        public Corners only(boolean left, boolean right) {
            return new Corners(left ? topLeft : NONE, right ? topRight : NONE, right ? bottomRight : NONE, left ? bottomLeft : NONE);
        }
    }

    /** A percentage refers to the width or height of the box. */
    public record Radius(Size x, Size y) {
    }

    /**
     * @param spread how much larger than the box the shadow is
     * @param color null if it is transparent
     */
    public record Shadow(boolean inside, double x, double y, double blur, double spread, Integer color) {
    }
}
