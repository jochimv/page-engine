package pageengine.css;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** The properties that the engine knows, without the shorthands. */
public enum Property {
    DISPLAY, POSITION, TOP, RIGHT, BOTTOM, LEFT, BOX_SIZING, WIDTH, HEIGHT, MIN_WIDTH, MAX_WIDTH, MIN_HEIGHT, MAX_HEIGHT,
    MARGIN_TOP, MARGIN_RIGHT, MARGIN_BOTTOM, MARGIN_LEFT,
    PADDING_TOP, PADDING_RIGHT, PADDING_BOTTOM, PADDING_LEFT,
    BORDER_TOP_WIDTH, BORDER_RIGHT_WIDTH, BORDER_BOTTOM_WIDTH, BORDER_LEFT_WIDTH,
    BORDER_TOP_STYLE, BORDER_RIGHT_STYLE, BORDER_BOTTOM_STYLE, BORDER_LEFT_STYLE,
    BORDER_TOP_COLOR, BORDER_RIGHT_COLOR, BORDER_BOTTOM_COLOR, BORDER_LEFT_COLOR,
    BORDER_TOP_LEFT_RADIUS, BORDER_TOP_RIGHT_RADIUS, BORDER_BOTTOM_RIGHT_RADIUS, BORDER_BOTTOM_LEFT_RADIUS,
    BOX_SHADOW, OPACITY, OVERFLOW,
    COLOR, BACKGROUND_COLOR, BACKGROUND_IMAGE, BACKGROUND_REPEAT, BACKGROUND_POSITION, BACKGROUND_SIZE, FONT_SIZE, FONT_WEIGHT, FONT_STYLE, LINE_HEIGHT,
    TEXT_ALIGN, TEXT_INDENT, TEXT_TRANSFORM, LETTER_SPACING, WHITE_SPACE, OVERFLOW_WRAP, WORD_BREAK,
    TEXT_DECORATION_LINE, TEXT_DECORATION_STYLE, TEXT_DECORATION_COLOR,
    VERTICAL_ALIGN, CONTENT, LIST_STYLE_TYPE, LIST_STYLE_POSITION;

    private static final Map<String, Property> BY_NAME =
            Arrays.stream(values()).collect(Collectors.toMap(Property::cssName, property -> property));

    private static final Set<String> SHORTHANDS = Set.of("margin", "padding", "border", "border-top", "border-right",
            "border-bottom", "border-left", "border-width", "border-style", "border-color", "text-decoration", "list-style",
            "background", "border-radius");

    private String cssName() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** The property with this name, or all that a shorthand with this name sets. */
    static List<Property> allOf(String name) {
        if (!SHORTHANDS.contains(name)) {
            return BY_NAME.containsKey(name) ? List.of(BY_NAME.get(name)) : List.of();
        }
        boolean borderPart = Set.of("border-width", "border-style", "border-color", "border-radius").contains(name);
        String start = borderPart ? "border-" : name + "-";
        String end = borderPart ? name.substring("border".length()) : "";
        return Arrays.stream(values())
                .filter(property -> property.cssName().startsWith(start) && property.cssName().endsWith(end))
                // The other shorthands for borders leave the radius alone.
                .filter(property -> name.equals("border-radius") || !property.cssName().endsWith("-radius")).toList();
    }

    /** Returns null if the engine does not know the property. */
    static Property named(String name) {
        return BY_NAME.get(name);
    }
}
