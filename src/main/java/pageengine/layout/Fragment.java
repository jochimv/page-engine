package pageengine.layout;

import pageengine.html.Element;
import pageengine.style.Border;
import pageengine.style.Effects;
import pageengine.style.ListStyle;
import pageengine.style.Sides;
import pageengine.style.Style;

/** A part of a line. */
public sealed interface Fragment {

    Fragment movedBy(double dx, double dy);

    /**
     * @param baseline the vertical position of the line on which the letters stand
     * @param extraPerSpace what is added to the width of every space to justify the line
     */
    record Text(String text, Style style, double x, double baseline, double width, double extraPerSpace)
            implements Fragment {

        @Override
        public Text movedBy(double dx, double dy) {
            return new Text(text, style, x + dx, baseline + dy, width, extraPerSpace);
        }
    }

    /** A block that stands in the line like a letter. */
    record Box(BlockBox box) implements Fragment {

        @Override
        public Box movedBy(double dx, double dy) {
            box.moveBy(dx, dy);
            return this;
        }
    }

    /** The sign in front of a list item, which is as high as it is wide. */
    record Symbol(ListStyle.Type type, int color, double x, double y, double size) implements Fragment {

        @Override
        public Symbol movedBy(double dx, double dy) {
            return new Symbol(type, color, x + dx, y + dy, size);
        }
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

        @Override
        public Inline movedBy(double dx, double dy) {
            return new Inline(element, style, x + dx, y + dy, width, height, start, end);
        }

        public Effects.Corners visibleCorners() {
            return style.effects().corners().only(start, end);
        }

        /** The border without the left or right side if the element goes on in another line. */
        public Sides<Border> visibleBorder() {
            Sides<Border> border = style.border();
            return new Sides<>(border.top(), end ? border.right() : NONE, border.bottom(), start ? border.left() : NONE);
        }
    }
}
