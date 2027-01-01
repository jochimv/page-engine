package pageengine.css;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import pageengine.css.CssToken.Type;

/** Reads single values. Everything here returns null if the value is not allowed for the property. */
final class ValueParser {

    private static final Map<String, Integer> COLORS = loadColors();
    private static final Set<String> BORDER_STYLES = Set.of("none", "hidden", "dotted", "dashed", "solid", "double",
            "groove", "ridge", "inset", "outset");
    private static final Set<String> FONT_SIZES = Set.of("xx-small", "x-small", "small", "medium", "large", "x-large",
            "xx-large", "smaller", "larger");

    private static final double PX_PER_PT = 96.0 / 72;

    private ValueParser() {
    }

    /** @param component the tokens of one value: a single token, or a function up to its closing bracket */
    static Value parse(Property property, List<CssToken> component) {
        return switch (property) {
            case DISPLAY -> keyword(component, Set.of("block", "inline", "inline-block", "list-item", "none"));
            case POSITION -> keyword(component, Set.of("static", "relative"));
            case BOX_SIZING -> keyword(component, Set.of("content-box", "border-box"));
            case MAX_WIDTH, MAX_HEIGHT -> firstOf(keyword(component, Set.of("none")), notNegative(size(component)));
            case WIDTH, HEIGHT, MIN_WIDTH, MIN_HEIGHT -> firstOf(keyword(component, Set.of("auto")), notNegative(size(component)));
            case MARGIN_TOP, MARGIN_RIGHT, MARGIN_BOTTOM, MARGIN_LEFT, TOP, RIGHT, BOTTOM, LEFT ->
                    firstOf(keyword(component, Set.of("auto")), size(component));
            case PADDING_TOP, PADDING_RIGHT, PADDING_BOTTOM, PADDING_LEFT -> notNegative(size(component));
            case BORDER_TOP_WIDTH, BORDER_RIGHT_WIDTH, BORDER_BOTTOM_WIDTH, BORDER_LEFT_WIDTH ->
                    firstOf(keyword(component, Set.of("thin", "medium", "thick")), notNegative(length(component)));
            case BORDER_TOP_STYLE, BORDER_RIGHT_STYLE, BORDER_BOTTOM_STYLE, BORDER_LEFT_STYLE ->
                    keyword(component, BORDER_STYLES);
            case BORDER_TOP_COLOR, BORDER_RIGHT_COLOR, BORDER_BOTTOM_COLOR, BORDER_LEFT_COLOR, BACKGROUND_COLOR,
                    TEXT_DECORATION_COLOR ->
                    firstOf(keyword(component, Set.of("transparent", "currentcolor")), color(component));
            case BORDER_TOP_LEFT_RADIUS, BORDER_TOP_RIGHT_RADIUS, BORDER_BOTTOM_RIGHT_RADIUS, BORDER_BOTTOM_LEFT_RADIUS ->
                    notNegative(size(component));
            case BOX_SHADOW -> keyword(component, Set.of("none"));
            case OPACITY -> firstOf(number(component), component.get(0).is(Type.PERCENTAGE)
                    ? new Value.Number(component.get(0).number() / 100) : null);
            case OVERFLOW -> keyword(component, Set.of("visible", "hidden", "clip"));
            case BACKGROUND_IMAGE -> firstOf(keyword(component, Set.of("none")),
                    component.get(0).is(Type.URL) ? new Value.Url(component.get(0).text()) : null);
            case BACKGROUND_REPEAT -> keyword(component, Set.of("repeat", "repeat-x", "repeat-y", "no-repeat"));
            case BACKGROUND_SIZE -> firstOf(keyword(component, Set.of("auto", "cover", "contain")), notNegative(size(component)));
            case BACKGROUND_POSITION -> firstOf(keyword(component, Set.of("left", "right", "top", "bottom", "center")),
                    size(component));
            case COLOR -> firstOf(keyword(component, Set.of("currentcolor")), color(component));
            case FONT_SIZE -> firstOf(keyword(component, FONT_SIZES), notNegative(size(component)));
            case FONT_WEIGHT -> firstOf(keyword(component, Set.of("normal", "bold", "bolder", "lighter")),
                    fontWeight(component));
            case FONT_STYLE -> keyword(component, Set.of("normal", "italic", "oblique"));
            case LINE_HEIGHT -> firstOf(keyword(component, Set.of("normal")),
                    notNegative(firstOf(number(component), size(component))));
            case TEXT_ALIGN -> keyword(component, Set.of("left", "right", "center", "justify"));
            case TEXT_INDENT -> size(component);
            case TEXT_TRANSFORM -> keyword(component, Set.of("none", "uppercase", "lowercase", "capitalize"));
            case LETTER_SPACING -> firstOf(keyword(component, Set.of("normal")), length(component));
            case WHITE_SPACE -> keyword(component, Set.of("normal", "nowrap", "pre", "pre-wrap", "pre-line"));
            case OVERFLOW_WRAP -> keyword(component, Set.of("normal", "break-word", "anywhere"));
            case WORD_BREAK -> keyword(component, Set.of("normal", "break-all", "break-word"));
            case VERTICAL_ALIGN -> firstOf(size(component), keyword(component, Set.of("baseline", "sub", "super", "middle",
                    "text-top", "text-bottom", "top", "bottom")));
            case LIST_STYLE_TYPE -> keyword(component, Set.of("none", "disc", "circle", "square", "decimal", "lower-alpha",
                    "upper-alpha", "lower-latin", "upper-latin", "lower-roman", "upper-roman"));
            case CONTENT -> firstOf(keyword(component, Set.of("none", "normal")),
                    component.get(0).is(Type.STRING) ? new Value.Text(component.get(0).text()) : null);
            case LIST_STYLE_POSITION -> keyword(component, Set.of("inside", "outside"));
            case TEXT_DECORATION_LINE -> keyword(component, Set.of("none", "underline", "overline", "line-through"));
            case TEXT_DECORATION_STYLE -> keyword(component, Set.of("solid", "double", "dotted", "dashed"));
        };
    }

    private static Value firstOf(Value first, Value second) {
        return first != null ? first : second;
    }

    private static Value keyword(List<CssToken> component, Set<String> allowed) {
        String name = component.get(0).text().toLowerCase(Locale.ROOT);
        return component.get(0).is(Type.IDENT) && allowed.contains(name) ? new Value.Keyword(name) : null;
    }

    /** A length or a percentage. */
    private static Value size(List<CssToken> component) {
        CssToken token = component.get(0);
        if (Calculation.isCalculation(component)) {
            return Calculation.read(component) instanceof Value.Sum sum ? sum : null;
        }
        return token.is(Type.PERCENTAGE) ? new Value.Percentage(token.number()) : length(component);
    }

    static Value length(List<CssToken> component) {
        CssToken token = component.get(0);
        if (Calculation.isCalculation(component)) {
            return Calculation.read(component) instanceof Value.Sum sum && sum.percentage() == 0 ? sum : null;
        }
        if (token.is(Type.NUMBER) && token.number() == 0) {
            return new Value.Length(0, Unit.PX);
        }
        if (!token.is(Type.DIMENSION)) {
            return null;
        }
        return switch (token.unit()) {
            case "px" -> new Value.Length(token.number(), Unit.PX);
            case "pt" -> new Value.Length(token.number() * PX_PER_PT, Unit.PX);
            case "em" -> new Value.Length(token.number(), Unit.EM);
            case "rem" -> new Value.Length(token.number(), Unit.REM);
            case "vw" -> new Value.Length(token.number(), Unit.VW);
            case "vh" -> new Value.Length(token.number(), Unit.VH);
            default -> null;
        };
    }

    private static Value number(List<CssToken> component) {
        CssToken token = component.get(0);
        if (Calculation.isCalculation(component)) {
            return Calculation.read(component) instanceof Value.Number number ? number : null;
        }
        return token.is(Type.NUMBER) ? new Value.Number(token.number()) : null;
    }

    private static Value fontWeight(List<CssToken> component) {
        return number(component) instanceof Value.Number weight && weight.amount() >= 1 && weight.amount() <= 1000
                ? weight : null;
    }

    private static Value notNegative(Value value) {
        boolean negative = switch (value) {
            case Value.Length length -> length.amount() < 0;
            case Value.Percentage percentage -> percentage.amount() < 0;
            case Value.Number number -> number.amount() < 0;
            case null, default -> false;
        };
        return negative ? null : value;
    }

    private static Value color(List<CssToken> component) {
        CssToken token = component.get(0);
        Integer rgb = switch (token.type()) {
            case IDENT -> COLORS.get(token.text().toLowerCase(Locale.ROOT));
            case ID, HASH -> hexColor(token.text());
            case FUNCTION -> Set.of("rgb", "rgba").contains(token.text().toLowerCase(Locale.ROOT)) ? rgbFunction(component) : null;
            default -> null;
        };
        return rgb == null ? null : new Value.Color(rgb);
    }

    /** Reads three or six digits, or four or eight if the color is translucent. */
    private static Integer hexColor(String digits) {
        if (!digits.matches("[0-9a-fA-F]{3,4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) {
            return null;
        }
        String all = digits.length() < 6 ? digits.replaceAll(".", "$0$0") : digits;
        int alpha = all.length() == 6 ? 255 : Integer.parseInt(all.substring(6), 16);
        return (255 - alpha) << 24 | Integer.parseInt(all.substring(0, 6), 16);
    }

    /** Reads {@code rgb(1, 2, 3)}, {@code rgba(10%, 20%, 30%, 0.5)} and {@code rgb(1 2 3 / 50%)}. */
    private static Integer rgbFunction(List<CssToken> component) {
        List<CssToken> parts = new ArrayList<>(component.subList(1, component.size()));
        if (!parts.isEmpty() && parts.get(parts.size() - 1).isSign(")")) {
            parts.remove(parts.size() - 1);
        }
        parts.removeIf(token -> token.is(Type.SPACE));
        List<CssToken> numbers = parts.stream().filter(token -> !token.is(Type.SIGN)).toList();
        String signs = parts.stream().filter(token -> token.is(Type.SIGN)).map(CssToken::text).collect(Collectors.joining());
        boolean withCommas = signs.equals(",".repeat(Math.max(0, numbers.size() - 1))) && parts.size() > 1 && parts.get(1).isSign(",");
        boolean withSpaces = signs.equals("/".repeat(Math.max(0, numbers.size() - 3)));
        boolean inOrder = parts.stream().limit(withCommas ? 0 : 3).noneMatch(token -> token.is(Type.SIGN));
        if (numbers.size() < 3 || numbers.size() > 4 || !(withCommas || withSpaces) || !inOrder) {
            return null;
        }
        Type type = numbers.get(0).type();
        int rgb = 0;
        for (CssToken part : numbers.subList(0, 3)) {
            if (part.type() != type || (type != Type.NUMBER && type != Type.PERCENTAGE)) {
                return null;
            }
            rgb = rgb << 8 | toByte(type == Type.NUMBER ? part.number() : part.number() * 255 / 100);
        }
        if (numbers.size() == 4) {
            CssToken alpha = numbers.get(3);
            if (!alpha.is(Type.NUMBER) && !alpha.is(Type.PERCENTAGE)) {
                return null;
            }
            rgb |= (255 - toByte(alpha.number() * (alpha.is(Type.NUMBER) ? 255 : 2.55))) << 24;
        }
        return rgb;
    }

    private static int toByte(double amount) {
        return (int) Math.round(Math.clamp(amount, 0, 255));
    }

    private static Map<String, Integer> loadColors() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                ValueParser.class.getResourceAsStream("colors.txt"), StandardCharsets.UTF_8))) {
            return reader.lines().map(line -> line.split(" "))
                    .collect(Collectors.toMap(parts -> parts[0], parts -> Integer.valueOf(parts[1], 16)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
