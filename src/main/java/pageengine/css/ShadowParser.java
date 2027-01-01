package pageengine.css;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Reads the values of {@code box-shadow}. */
final class ShadowParser {

    private static final Value ZERO = new Value.Length(0, Unit.PX);

    private ShadowParser() {
    }

    /** Returns null if something is not allowed. */
    static Map<Property, Value> parse(List<List<CssToken>> components) {
        List<Value.Shadow> shadows = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= components.size(); i++) {
            if (i == components.size() || components.get(i).get(0).isSign(",")) {
                Value.Shadow shadow = readShadow(components.subList(start, i));
                if (shadow == null) {
                    boolean none = components.size() == 1 && components.get(0).get(0).isIdent("none");
                    return none ? Map.of(Property.BOX_SHADOW, new Value.Keyword("none")) : null;
                }
                shadows.add(shadow);
                start = i + 1;
            }
        }
        return Map.of(Property.BOX_SHADOW, new Value.Shadows(List.copyOf(shadows)));
    }

    /** Reads two to four lengths in a row, with a color and the word "inset" before or after them. */
    private static Value.Shadow readShadow(List<List<CssToken>> components) {
        List<Value> lengths = new ArrayList<>();
        Value color = null;
        boolean inside = false;
        boolean lengthsEnded = false;
        for (List<CssToken> component : components) {
            Value length = ValueParser.length(component);
            if (length != null) {
                if (lengthsEnded) {
                    return null;
                }
                lengths.add(length);
                continue;
            }
            lengthsEnded = !lengths.isEmpty();
            Value read = ValueParser.parse(Property.BACKGROUND_COLOR, component);
            if (component.get(0).isIdent("inset") && !inside) {
                inside = true;
            } else if (read != null && color == null) {
                color = read;
            } else {
                return null;
            }
        }
        boolean negativeBlur = lengths.size() > 2 && lengths.get(2) instanceof Value.Length(double amount, Unit unit) && amount < 0;
        if (lengths.size() < 2 || lengths.size() > 4 || negativeBlur) {
            return null;
        }
        return new Value.Shadow(inside, lengths.get(0), lengths.get(1), lengths.size() > 2 ? lengths.get(2) : ZERO,
                lengths.size() > 3 ? lengths.get(3) : ZERO, color);
    }
}
