package pageengine.css;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import pageengine.css.CssToken.Type;

/** Turns one written declaration into declarations of single properties, which are more than one for a shorthand. */
final class DeclarationParser {

    private static final List<String> SIDES = List.of("top", "right", "bottom", "left");
    private static final Set<String> FOR_ALL_PROPERTIES = Set.of("inherit", "initial", "unset");

    private DeclarationParser() {
    }

    /** Returns an empty list if the property is not known or the value is not allowed. */
    static List<Declaration> parse(String writtenName, List<CssToken> value) {
        String name = writtenName.toLowerCase(Locale.ROOT);
        List<List<CssToken>> components = components(value);
        boolean important = removeImportant(components);
        if (name.startsWith("--")) {
            return List.of(new Declaration.Custom(writtenName, joined(components), important));
        }
        if (Variables.areIn(value)) {
            return List.of(new Declaration.WithVariables(name, joined(components), important));
        }
        Map<Property, Value> values = new LinkedHashMap<>();
        boolean valid = !components.isEmpty() && readValues(name, components, values);
        if (!valid) {
            return List.of();
        }
        return values.entrySet().stream()
                .map(entry -> (Declaration) new Declaration.Known(entry.getKey(), entry.getValue(), important))
                .toList();
    }

    /** The tokens of all components, with a space between them. */
    private static List<CssToken> joined(List<List<CssToken>> components) {
        List<CssToken> tokens = new ArrayList<>();
        for (List<CssToken> component : components) {
            if (!tokens.isEmpty()) {
                tokens.add(CssToken.of(Type.SPACE, " "));
            }
            tokens.addAll(component);
        }
        return List.copyOf(tokens);
    }

    /** Splits at spaces, but keeps functions together, and lets every other token stand for itself. */
    private static List<List<CssToken>> components(List<CssToken> value) {
        List<List<CssToken>> components = new ArrayList<>();
        int position = 0;
        while (position < value.size()) {
            int end = TokenLists.endOfComponent(value, position);
            if (!value.get(position).is(Type.SPACE)) {
                components.add(value.subList(position, end));
            }
            position = end;
        }
        return components;
    }

    private static boolean removeImportant(List<List<CssToken>> components) {
        int size = components.size();
        boolean important = size >= 2 && components.get(size - 2).get(0).isSign("!")
                && components.get(size - 1).get(0).isIdent("important");
        if (important) {
            components.subList(size - 2, size).clear();
        }
        return important;
    }

    private static boolean readValues(String name, List<List<CssToken>> components, Map<Property, Value> values) {
        return switch (name) {
            case "margin", "padding" -> readSides(name + "-%s", components, values);
            case "border-width", "border-style", "border-color" ->
                    readSides(name.replace("border-", "border-%s-"), components, values);
            case "border" -> readBorder(SIDES, components, values);
            case "border-top", "border-right", "border-bottom", "border-left" ->
                    readBorder(List.of(name.substring("border-".length())), components, values);
            case "text-decoration" -> readTextDecoration(components, values);
            case "text-decoration-line" -> readLines(components, values) && values.size() == 1;
            case "background" -> putAll(Property.allOf(name), components, values, BackgroundParser::parse);
            case "background-position" -> putAll(List.of(Property.BACKGROUND_POSITION), components, values,
                    parts -> single(Property.BACKGROUND_POSITION, BackgroundParser.position(parts)));
            case "background-size" -> putAll(List.of(Property.BACKGROUND_SIZE), components, values,
                    parts -> single(Property.BACKGROUND_SIZE, BackgroundParser.size(parts)));
            case "border-radius" -> putAll(Property.allOf(name), components, values, DeclarationParser::readCorners);
            case "border-top-left-radius", "border-top-right-radius", "border-bottom-right-radius",
                    "border-bottom-left-radius" -> readCorner(Property.named(name), components, values);
            case "box-shadow" -> putAll(List.of(Property.BOX_SHADOW), components, values, ShadowParser::parse);
            case "content" -> readContent(components, values);
            case "list-style" -> readListStyle(components, values);
            case "word-wrap" -> readValues("overflow-wrap", components, values);
            default -> {
                Property property = Property.named(name);
                yield property != null && components.size() == 1 && put(property, components.get(0), values);
            }
        };
    }

    /** One value is for all sides, two for vertical and horizontal, three for top, horizontal and bottom. */
    private static boolean readSides(String pattern, List<List<CssToken>> components, Map<Property, Value> values) {
        int count = components.size();
        if (count > 4) {
            return false;
        }
        int[] component = {0, count > 1 ? 1 : 0, count > 2 ? 2 : 0, count > 3 ? 3 : count > 1 ? 1 : 0};
        for (int side = 0; side < 4; side++) {
            Property property = Property.named(pattern.formatted(SIDES.get(side)));
            boolean forAll = globalValue(components.get(component[side])) != null;
            if ((forAll && count > 1) || !put(property, components.get(component[side]), values)) {
                return false;
            }
        }
        return true;
    }

    /** Reads width, style and color in any order. What is missing gets its initial value. */
    private static boolean readBorder(List<String> sides, List<List<CssToken>> components, Map<Property, Value> values) {
        List<String> parts = new ArrayList<>(List.of("width", "style", "color"));
        Value forAll = components.size() == 1 ? globalValue(components.get(0)) : null;
        for (String side : sides) {
            for (String part : parts) {
                values.put(Property.named("border-" + side + "-" + part),
                        forAll != null ? forAll : new Value.Keyword("initial"));
            }
        }
        if (forAll != null) {
            return true;
        }
        for (List<CssToken> component : components) {
            String found = null;
            for (String part : parts) {
                Value value = ValueParser.parse(Property.named("border-top-" + part), component);
                if (value != null) {
                    found = part;
                    sides.forEach(side -> values.put(Property.named("border-" + side + "-" + part), value));
                    break;
                }
            }
            if (!parts.remove(found)) {
                return false;
            }
        }
        return true;
    }

    /** Reads lines, a style and a color in any order. What is missing gets its initial value. */
    private static boolean readTextDecoration(List<List<CssToken>> components, Map<Property, Value> values) {
        List<List<CssToken>> lines = new ArrayList<>();
        Value forAll = components.size() == 1 ? globalValue(components.get(0)) : null;
        for (List<CssToken> component : components) {
            Property property = null;
            for (Property part : List.of(Property.TEXT_DECORATION_STYLE, Property.TEXT_DECORATION_COLOR)) {
                if (ValueParser.parse(part, component) != null) {
                    property = part;
                }
            }
            if (property == null) {
                lines.add(component);
            } else if (values.put(property, ValueParser.parse(property, component)) != null) {
                return false;
            }
        }
        values.putIfAbsent(Property.TEXT_DECORATION_STYLE, forAll != null ? forAll : new Value.Keyword("initial"));
        values.putIfAbsent(Property.TEXT_DECORATION_COLOR, forAll != null ? forAll : new Value.Keyword("initial"));
        if (lines.stream().anyMatch(line -> globalValue(line) != null) && forAll == null) {
            return false;
        }
        if (lines.isEmpty()) {
            values.put(Property.TEXT_DECORATION_LINE, new Value.Keyword("initial"));
            return true;
        }
        return readLines(lines, values);
    }

    /** Joins the names of several lines into one keyword, such as "underline overline". */
    private static boolean readLines(List<List<CssToken>> components, Map<Property, Value> values) {
        if (components.size() == 1) {
            return put(Property.TEXT_DECORATION_LINE, components.get(0), values);
        }
        Set<String> names = new LinkedHashSet<>();
        for (List<CssToken> component : components) {
            if (!(ValueParser.parse(Property.TEXT_DECORATION_LINE, component) instanceof Value.Keyword(String name))
                    || name.equals("none") || !names.add(name)) {
                return false;
            }
        }
        values.put(Property.TEXT_DECORATION_LINE, new Value.Keyword(String.join(" ", names)));
        return true;
    }

    /** Joins strings that are written one after the other. */
    private static boolean readContent(List<List<CssToken>> components, Map<Property, Value> values) {
        StringBuilder text = new StringBuilder();
        for (List<CssToken> component : components) {
            if (!component.get(0).is(Type.STRING)) {
                return components.size() == 1 && put(Property.CONTENT, component, values);
            }
            text.append(component.get(0).text());
        }
        values.put(Property.CONTENT, new Value.Text(text.toString()));
        return true;
    }

    /** Reads a type and a position in any order. What is missing gets its initial value. */
    private static boolean readListStyle(List<List<CssToken>> components, Map<Property, Value> values) {
        Value forAll = components.size() == 1 ? globalValue(components.get(0)) : null;
        if (forAll == null) {
            for (List<CssToken> component : components) {
                Property property = ValueParser.parse(Property.LIST_STYLE_TYPE, component) != null
                        ? Property.LIST_STYLE_TYPE : Property.LIST_STYLE_POSITION;
                Value value = ValueParser.parse(property, component);
                if (value == null || values.put(property, value) != null) {
                    return false;
                }
            }
        }
        Value missing = forAll != null ? forAll : new Value.Keyword("initial");
        values.putIfAbsent(Property.LIST_STYLE_TYPE, missing);
        values.putIfAbsent(Property.LIST_STYLE_POSITION, missing);
        return true;
    }

    /** Reads up to four horizontal radiuses and, after a slash, up to four vertical ones. Returns null if that fails. */
    private static Map<Property, Value> readCorners(List<List<CssToken>> components) {
        int slash = 0;
        while (slash < components.size() && !components.get(slash).get(0).isSign("/")) {
            slash++;
        }
        List<Value> horizontal = fourRadiuses(components.subList(0, slash));
        List<Value> vertical = slash == components.size() ? horizontal
                : fourRadiuses(components.subList(slash + 1, components.size()));
        if (horizontal == null || vertical == null) {
            return null;
        }
        Map<Property, Value> values = new LinkedHashMap<>();
        for (int i = 0; i < 4; i++) {
            values.put(Property.allOf("border-radius").get(i), new Value.Pair(horizontal.get(i), vertical.get(i)));
        }
        return values;
    }

    /** Missing values are those of the opposite corner, or else the first one. */
    private static List<Value> fourRadiuses(List<List<CssToken>> components) {
        List<Value> radiuses = new ArrayList<>();
        for (List<CssToken> component : components) {
            radiuses.add(ValueParser.parse(Property.BORDER_TOP_LEFT_RADIUS, component));
        }
        if (radiuses.isEmpty() || radiuses.size() > 4 || radiuses.contains(null)) {
            return null;
        }
        for (int i = radiuses.size(); i < 4; i++) {
            radiuses.add(radiuses.get(Math.max(0, i - 2)));
        }
        return radiuses;
    }

    private static boolean readCorner(Property property, List<List<CssToken>> components, Map<Property, Value> values) {
        if (components.size() > 2) {
            return false;
        }
        return putAll(List.of(property), components, values, parts -> {
            Value x = ValueParser.parse(property, parts.get(0));
            Value y = ValueParser.parse(property, parts.get(parts.size() - 1));
            return x == null || y == null ? null : Map.of(property, new Value.Pair(x, y));
        });
    }

    /**
     * Sets several properties at once.
     *
     * @param reader returns their values, or null if something is not allowed
     */
    private static boolean putAll(List<Property> properties, List<List<CssToken>> components, Map<Property, Value> values,
            Function<List<List<CssToken>>, Map<Property, Value>> reader) {
        Value forAll = components.size() == 1 ? globalValue(components.get(0)) : null;
        if (forAll != null) {
            properties.forEach(property -> values.put(property, forAll));
            return true;
        }
        Map<Property, Value> read = reader.apply(components);
        if (read != null) {
            properties.forEach(property -> values.put(property, read.get(property)));
        }
        return read != null;
    }

    private static Map<Property, Value> single(Property property, Value value) {
        return value == null ? null : Map.of(property, value);
    }

    private static boolean put(Property property, List<CssToken> component, Map<Property, Value> values) {
        Value value = globalValue(component);
        if (value == null) {
            value = ValueParser.parse(property, component);
        }
        values.put(property, value);
        return value != null;
    }

    private static Value globalValue(List<CssToken> component) {
        String name = component.get(0).text().toLowerCase(Locale.ROOT);
        return component.get(0).is(Type.IDENT) && FOR_ALL_PROPERTIES.contains(name) ? new Value.Keyword(name) : null;
    }
}
