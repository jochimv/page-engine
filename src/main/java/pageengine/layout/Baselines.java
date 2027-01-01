package pageengine.layout;

import java.util.ArrayList;
import java.util.List;
import pageengine.font.TextFont;
import pageengine.style.Style;
import pageengine.style.VerticalAlign;

/**
 * Finds the height of a line, and where the baseline of every element in it is. Elements that are aligned with the top or
 * bottom of the line only get their place once all others have one.
 */
final class Baselines {

    /** Elements whose positions depend on each other. Distances are measured from a shared baseline. */
    private static final class Group {

        private final VerticalAlign.Position position;
        private double above = Double.NEGATIVE_INFINITY;
        private double below = Double.NEGATIVE_INFINITY;
        private double baseline;

        Group(VerticalAlign.Position position) {
            this.position = position;
        }

        double height() {
            return above + below;
        }
    }

    /** @param shift how far the baseline is below the one of the group */
    record Place(Group group, double shift) {

        double baseline() {
            return group.baseline + shift;
        }
    }

    private final Group mainGroup = new Group(VerticalAlign.Position.BASELINE);
    private final List<Group> otherGroups = new ArrayList<>();
    private final Place blockPlace = new Place(mainGroup, 0);
    private double top;
    private double height;

    Baselines(Style blockStyle) {
        stretch(blockPlace, heightAbove(blockStyle), blockStyle.lineHeightInPx() - heightAbove(blockStyle));
    }

    Place blockPlace() {
        return blockPlace;
    }

    /** Adds an inline element. */
    Place add(Style style, Style parentStyle, Place parent) {
        double above = heightAbove(style);
        return add(style.verticalAlign(), above, style.lineHeightInPx() - above, parentStyle, parent);
    }

    /**
     * @param above how far the element goes up from its baseline
     * @param below how far it goes down
     */
    Place add(VerticalAlign align, double above, double below, Style parentStyle, Place parent) {
        TextFont font = parentStyle.font();
        double shift = switch (align.position()) {
            case BASELINE -> -align.raise();
            case SUB -> font.size() / 5 + 1;
            case SUPER -> -font.size() / 3 - 1;
            case MIDDLE -> (above - below - font.xHeight()) / 2;
            case TEXT_TOP -> above - font.ascent();
            case TEXT_BOTTOM -> font.descent() - below;
            case TOP, BOTTOM -> 0;
        };
        Place place;
        if (align.position() == VerticalAlign.Position.TOP || align.position() == VerticalAlign.Position.BOTTOM) {
            Group group = new Group(align.position());
            otherGroups.add(group);
            place = new Place(group, 0);
        } else {
            place = new Place(parent.group, parent.shift + shift);
        }
        stretch(place, above, below);
        return place;
    }

    private static void stretch(Place place, double above, double below) {
        place.group.above = Math.max(place.group.above, above - place.shift);
        place.group.below = Math.max(place.group.below, below + place.shift);
    }

    /** The space above the baseline in a line with text in this style. What the font does not need is divided by two. */
    private static double heightAbove(Style style) {
        TextFont font = style.font();
        return font.ascent() + Math.floor((style.lineHeightInPx() - font.ascent() - font.descent()) / 2);
    }

    /** Fixes all positions, once everything has been added. */
    void place(double lineTop) {
        double above = mainGroup.above;
        double below = mainGroup.below;
        for (Group group : otherGroups) {
            if (group.position == VerticalAlign.Position.TOP) {
                below = Math.max(below, group.height() - mainGroup.above);
            } else {
                above = Math.max(above, group.height() - mainGroup.below);
            }
        }
        top = lineTop;
        height = above + below;
        mainGroup.baseline = top + above;
        for (Group group : otherGroups) {
            group.baseline = group.position == VerticalAlign.Position.TOP ? top + group.above : top + height - group.below;
        }
    }

    double height() {
        return height;
    }
}
