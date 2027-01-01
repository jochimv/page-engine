package pageengine.layout;

import java.util.List;

/** @param fragments what is in the line; an inline element comes before its content */
public record Line(double x, double y, double width, double height, List<Fragment> fragments) {
}
