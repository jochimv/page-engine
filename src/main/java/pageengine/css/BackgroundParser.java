package pageengine.css;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads the properties of backgrounds that have several parts. Everything here returns null if a value is not allowed. */
final class BackgroundParser {

    private static final Value CENTER = new Value.Percentage(50);
    private static final Value.Keyword INITIAL = new Value.Keyword("initial");

    private BackgroundParser() {
    }

    /** Reads the parts of the shorthand in any order. What is missing gets its initial value. */
    static Map<Property, Value> parse(List<List<CssToken>> components) {
        Map<Property, Value> values = new HashMap<>();
        List<List<CssToken>> position = new ArrayList<>();
        int i = 0;
        while (i < components.size()) {
            List<CssToken> component = components.get(i);
            Property property = simplePropertyOf(component);
            if (property != null) {
                if (values.put(property, ValueParser.parse(property, component)) != null) {
                    return null;
                }
                i++;
            } else if (component.get(0).isSign("/")) {
                int end = i + 1;
                while (end < components.size() && ValueParser.parse(Property.BACKGROUND_SIZE, components.get(end)) != null) {
                    end++;
                }
                Value size = size(components.subList(i + 1, end));
                if (position.isEmpty() || size == null || values.put(Property.BACKGROUND_SIZE, size) != null) {
                    return null;
                }
                i = end;
            } else {
                position.add(component);
                i++;
            }
        }
        if (!position.isEmpty()) {
            Value value = position(position);
            if (value == null) {
                return null;
            }
            values.put(Property.BACKGROUND_POSITION, value);
        }
        Property.allOf("background").forEach(property -> values.putIfAbsent(property, INITIAL));
        return values;
    }

    private static Property simplePropertyOf(List<CssToken> component) {
        for (Property property : List.of(Property.BACKGROUND_COLOR, Property.BACKGROUND_IMAGE, Property.BACKGROUND_REPEAT)) {
            if (ValueParser.parse(property, component) != null) {
                return property;
            }
        }
        return null;
    }

    /** One or two sizes, or a keyword. */
    static Value size(List<List<CssToken>> components) {
        List<Value> sizes = components.stream().map(part -> ValueParser.parse(Property.BACKGROUND_SIZE, part)).toList();
        boolean allowed = !sizes.isEmpty() && sizes.size() <= 2 && !sizes.contains(null);
        if (!allowed) {
            return null;
        }
        if (sizes.size() == 1) {
            return sizes.get(0) instanceof Value.Keyword ? sizes.get(0) : new Value.Pair(sizes.get(0), new Value.Keyword("auto"));
        }
        boolean covers = sizes.stream().anyMatch(size -> size.isKeyword("cover") || size.isKeyword("contain"));
        return covers ? null : new Value.Pair(sizes.get(0), sizes.get(1));
    }

    /** One or two places, or a distance from two sides such as {@code right 10px bottom 20px}. */
    static Value position(List<List<CssToken>> components) {
        List<Value> parts = new ArrayList<>();
        for (List<CssToken> component : components) {
            Value part = ValueParser.parse(Property.BACKGROUND_POSITION, component);
            if (part == null) {
                return null;
            }
            parts.add(part);
        }
        if (parts.size() == 4) {
            boolean swapped = isVertical(parts.get(0));
            Value x = fromSide(parts.get(swapped ? 2 : 0), parts.get(swapped ? 3 : 1), "left", "right");
            Value y = fromSide(parts.get(swapped ? 0 : 2), parts.get(swapped ? 1 : 3), "top", "bottom");
            return x == null || y == null ? null : new Value.Pair(x, y);
        }
        if (parts.size() > 2) {
            return null;
        }
        Value first = parts.get(0);
        Value second = parts.size() == 1 ? new Value.Keyword("center") : parts.get(1);
        boolean swapped = isVertical(first) && second instanceof Value.Keyword || isHorizontal(second) && first.isKeyword("center");
        Value x = place(swapped ? second : first, "left", "right");
        Value y = place(swapped ? first : second, "top", "bottom");
        return x == null || y == null ? null : new Value.Pair(x, y);
    }

    private static boolean isVertical(Value value) {
        return value.isKeyword("top") || value.isKeyword("bottom");
    }

    private static boolean isHorizontal(Value value) {
        return value.isKeyword("left") || value.isKeyword("right");
    }

    private static Value place(Value value, String start, String end) {
        if (!(value instanceof Value.Keyword(String name))) {
            return value;
        }
        return name.equals(start) ? new Value.Percentage(0) : name.equals(end) ? new Value.Percentage(100)
                : name.equals("center") ? CENTER : null;
    }

    private static Value fromSide(Value side, Value distance, String start, String end) {
        if (side.isKeyword(start)) {
            return distance instanceof Value.Keyword ? null : distance;
        }
        if (!side.isKeyword(end)) {
            return null;
        }
        return switch (distance) {
            case Value.Length(double amount, Unit unit) -> new Value.Sum(Map.of(unit, -amount), 100);
            case Value.Percentage(double amount) -> new Value.Percentage(100 - amount);
            default -> null;
        };
    }
}
