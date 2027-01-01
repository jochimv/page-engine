package pageengine.layout;

import pageengine.html.Element;
import pageengine.style.Border;
import pageengine.style.Sides;
import pageengine.style.Style;

/** A part of a line. */
public sealed interface Fragment {

    /**
     * @param baseline the vertical position of the line on which the letters stand
     * @param extraPerSpace what is added to the width of every space to justify the line
     */
    record Text(String text, Style style, double x, double baseline, double width, double extraPerSpace)
            implements Fragment {
    }

    /**
     * The part of an inline element that is in this line, up to the outer edge of its border.
     *
     * @param start whether the element starts here, so that it has a left border
     * @param end whether the element ends here, so that it has a right border
     */
    record Inline(Element element, Style style, double x, double y, double width, double height, boolean start,
            boolean end) implements Fragment {

        private static final Border NONE = new Border(0, Border.Line.NONE, null);

        /** The border without the left or right side if the element goes on in another line. */
        public Sides<Border> visibleBorder() {
            Sides<Border> border = style.border();
            return new Sides<>(border.top(), end ? border.right() : NONE, border.bottom(), start ? border.left() : NONE);
        }
    }
}
