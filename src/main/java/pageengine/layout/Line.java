package pageengine.layout;

import java.util.List;

/**
 * @param baseline the vertical position on which the letters stand
 * @param fragments what is in the line; an inline element comes before its content
 */
public record Line(double x, double y, double width, double height, double baseline, List<Fragment> fragments) {

    Line movedBy(double dx, double dy) {
        return new Line(x + dx, y + dy, width, height, baseline + dy,
                fragments.stream().map(fragment -> fragment.movedBy(dx, dy)).toList());
    }
}
