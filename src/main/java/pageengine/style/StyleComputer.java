package pageengine.style;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import pageengine.css.Property;
import pageengine.css.Value;
import pageengine.css.Variables;
import pageengine.font.TextFont;
import pageengine.image.Picture;
import pageengine.image.Pictures;

/** Turns the winning declarations of one element into its style. */
final class StyleComputer {

    private static final Set<Property> INHERITED = Set.of(Property.COLOR, Property.FONT_SIZE, Property.FONT_WEIGHT,
            Property.FONT_STYLE, Property.LINE_HEIGHT, Property.TEXT_ALIGN, Property.TEXT_INDENT, Property.TEXT_TRANSFORM,
            Property.LETTER_SPACING, Property.WHITE_SPACE, Property.OVERFLOW_WRAP, Property.WORD_BREAK,
            Property.LIST_STYLE_TYPE, Property.LIST_STYLE_POSITION);
    private static final Map<String, Integer> FONT_SIZES = Map.of("xx-small", 9, "x-small", 10, "small", 13,
            "medium", 16, "large", 18, "x-large", 24, "xx-large", 32);
    private static final Map<String, Integer> BORDER_WIDTHS = Map.of("thin", 1, "medium", 3, "thick", 5);

    private static final double MAX_FONT_SIZE = 10_000;
    /** Keeps sums of sizes far away from the point where numbers lose their fractions. */
    private static final double MAX_SIZE = 30_000_000;

    private final Map<Property, Value> values;
    private final Style parent;
    private final Viewport viewport;
    private final Pictures pictures;
    private final boolean isRoot;
    private final Variables variables;
    private final double rootFontSize;
    private final double fontSize;
    private final int color;

    private StyleComputer(Map<Property, Value> values, Style parent, Style root, Viewport viewport, Pictures pictures,
            Variables variables) {
        this.pictures = pictures;
        this.variables = variables;
        this.values = values;
        this.parent = parent == null ? Style.INITIAL : parent;
        this.viewport = viewport;
        isRoot = root == null;
        double remForFontSize = root == null ? Style.INITIAL.fontSize() : root.fontSize();
        fontSize = Math.min(MAX_FONT_SIZE,
                compute(Property.FONT_SIZE, Style::fontSize, value -> fontSize(value, remForFontSize)));
        rootFontSize = root == null ? fontSize : root.fontSize();
        color = compute(Property.COLOR, Style::color,
                value -> value instanceof Value.Color written ? written.rgb() : this.parent.color());
    }

    /**
     * @param parent the style of the parent element, or null for the root
     * @param root the style of the root element, or null for the root itself
     */
    static Style compute(Map<Property, Value> values, Style parent, Style root, Viewport viewport, Pictures pictures,
            Variables variables) {
        return new StyleComputer(values, parent, root, viewport, pictures, variables).compute();
    }

    private Style compute() {
        int fontWeight = compute(Property.FONT_WEIGHT, Style::fontWeight, this::fontWeight);
        boolean italic = compute(Property.FONT_STYLE, Style::italic, value -> !value.isKeyword("normal"));
        TextFont font = Style.font(fontSize, fontWeight, italic, 0);
        LineHeight lineHeight = compute(Property.LINE_HEIGHT, Style::lineHeight, this::lineHeight);
        Style.Display display = compute(Property.DISPLAY, Style::display, value -> keyword(value, Style.Display.class));
        if (isRoot && display != Style.Display.NONE) {
            display = Style.Display.BLOCK;
        }
        boolean moved = compute(Property.POSITION, style -> style.offset() != null, value -> value.isKeyword("relative"));
        return new Style(
                display,
                moved ? offset() : null,
                new Dimensions(
                        compute(Property.WIDTH, style -> style.dimensions().width(), this::notNegative),
                        compute(Property.MIN_WIDTH, style -> style.dimensions().minWidth(), this::notNegative),
                        compute(Property.MAX_WIDTH, style -> style.dimensions().maxWidth(), this::notNegative),
                        compute(Property.HEIGHT, style -> style.dimensions().height(), this::notNegative),
                        compute(Property.MIN_HEIGHT, style -> style.dimensions().minHeight(), this::notNegative),
                        compute(Property.MAX_HEIGHT, style -> style.dimensions().maxHeight(), this::notNegative),
                        compute(Property.BOX_SIZING, style -> style.dimensions().withEdges(),
                                value -> value.isKeyword("border-box"))),
                new Sides<>(
                        compute(Property.MARGIN_TOP, style -> style.margin().top(), this::size),
                        compute(Property.MARGIN_RIGHT, style -> style.margin().right(), this::size),
                        compute(Property.MARGIN_BOTTOM, style -> style.margin().bottom(), this::size),
                        compute(Property.MARGIN_LEFT, style -> style.margin().left(), this::size)),
                new Sides<>(
                        compute(Property.PADDING_TOP, style -> style.padding().top(), this::notNegative),
                        compute(Property.PADDING_RIGHT, style -> style.padding().right(), this::notNegative),
                        compute(Property.PADDING_BOTTOM, style -> style.padding().bottom(), this::notNegative),
                        compute(Property.PADDING_LEFT, style -> style.padding().left(), this::notNegative)),
                new Sides<>(
                        border(Property.BORDER_TOP_WIDTH, Property.BORDER_TOP_STYLE, Property.BORDER_TOP_COLOR,
                                style -> style.border().top()),
                        border(Property.BORDER_RIGHT_WIDTH, Property.BORDER_RIGHT_STYLE, Property.BORDER_RIGHT_COLOR,
                                style -> style.border().right()),
                        border(Property.BORDER_BOTTOM_WIDTH, Property.BORDER_BOTTOM_STYLE, Property.BORDER_BOTTOM_COLOR,
                                style -> style.border().bottom()),
                        border(Property.BORDER_LEFT_WIDTH, Property.BORDER_LEFT_STYLE, Property.BORDER_LEFT_COLOR,
                                style -> style.border().left())),
                color,
                compute(Property.BACKGROUND_COLOR, Style::backgroundColor, this::colorOrTransparent),
                backgroundImage(),
                effects(display),
                fontSize,
                fontWeight,
                italic,
                lineHeight,
                new TextStyle(
                        compute(Property.TEXT_ALIGN, style -> style.text().align(),
                                value -> keyword(value, TextStyle.Align.class)),
                        compute(Property.TEXT_INDENT, style -> style.text().indent(), this::size),
                        compute(Property.LETTER_SPACING, style -> style.text().letterSpacing(),
                                value -> size(value).toPx(0)),
                        compute(Property.TEXT_TRANSFORM, style -> style.text().transform(),
                                value -> keyword(value, TextStyle.Transform.class)),
                        compute(Property.WHITE_SPACE, style -> style.text().whiteSpace(),
                                value -> keyword(value, TextStyle.WhiteSpace.class)),
                        compute(Property.OVERFLOW_WRAP, style -> style.text().breaksWords(),
                                value -> !value.isKeyword("normal")),
                        compute(Property.WORD_BREAK, style -> style.text().breaksAnywhere(),
                                value -> value.isKeyword("break-all"))),
                decorations(font, display == Style.Display.INLINE_BLOCK ? List.of() : parent.decorations()),
                compute(Property.VERTICAL_ALIGN, Style::verticalAlign, value -> value instanceof Value.Keyword
                        ? new VerticalAlign(keyword(value, VerticalAlign.Position.class), 0)
                        : new VerticalAlign(VerticalAlign.Position.BASELINE, size(value).toPx(lineHeight.toPx(font)))),
                new ListStyle(
                        compute(Property.LIST_STYLE_TYPE, style -> style.listStyle().type(),
                                value -> keyword(value, ListStyle.Type.class)),
                        compute(Property.LIST_STYLE_POSITION, style -> style.listStyle().inside(),
                                value -> value.isKeyword("inside"))),
                compute(Property.CONTENT, Style::content, value -> value instanceof Value.Text(String text) ? text : null),
                variables);
    }

    private Offset offset() {
        return new Offset(
                compute(Property.TOP, style -> style.offset() == null ? Size.AUTO : style.offset().top(), this::size),
                compute(Property.RIGHT, style -> style.offset() == null ? Size.AUTO : style.offset().right(), this::size),
                compute(Property.BOTTOM, style -> style.offset() == null ? Size.AUTO : style.offset().bottom(), this::size),
                compute(Property.LEFT, style -> style.offset() == null ? Size.AUTO : style.offset().left(), this::size));
    }

    private BackgroundImage backgroundImage() {
        Picture picture = compute(Property.BACKGROUND_IMAGE,
                style -> style.backgroundImage() == null ? null : style.backgroundImage().picture(),
                value -> value instanceof Value.Url(String address) ? pictures.find(address) : null);
        if (picture == null) {
            return null;
        }
        // Position, size and repetition are not inherited even if a page asks for it, which is very rare.
        String repeat = background(Property.BACKGROUND_REPEAT, new Value.Keyword("repeat")) instanceof Value.Keyword(String name)
                ? name : "repeat";
        Value.Pair position = (Value.Pair) background(Property.BACKGROUND_POSITION,
                new Value.Pair(new Value.Percentage(0), new Value.Percentage(0)));
        Value size = background(Property.BACKGROUND_SIZE, new Value.Keyword("auto"));
        boolean given = size instanceof Value.Pair;
        return new BackgroundImage(picture, repeat.equals("repeat") || repeat.equals("repeat-x"),
                repeat.equals("repeat") || repeat.equals("repeat-y"), size(position.x()), size(position.y()),
                size.isKeyword("cover") ? BackgroundImage.Fit.COVER
                        : size.isKeyword("contain") ? BackgroundImage.Fit.CONTAIN : BackgroundImage.Fit.NONE,
                given ? notNegative(((Value.Pair) size).x()) : Size.AUTO, given ? notNegative(((Value.Pair) size).y()) : Size.AUTO);
    }

    private Effects effects(Style.Display display) {
        double opacity = compute(Property.OPACITY, style -> style.effects().opacity(),
                value -> Math.clamp(((Value.Number) value).amount(), 0, 1));
        return new Effects(
                new Effects.Corners(
                        compute(Property.BORDER_TOP_LEFT_RADIUS, style -> style.effects().corners().topLeft(), this::radius),
                        compute(Property.BORDER_TOP_RIGHT_RADIUS, style -> style.effects().corners().topRight(), this::radius),
                        compute(Property.BORDER_BOTTOM_RIGHT_RADIUS, style -> style.effects().corners().bottomRight(),
                                this::radius),
                        compute(Property.BORDER_BOTTOM_LEFT_RADIUS, style -> style.effects().corners().bottomLeft(),
                                this::radius)),
                compute(Property.BOX_SHADOW, style -> style.effects().shadows(), this::shadows),
                opacity,
                display == Style.Display.INLINE ? opacity * parent.effects().inlineOpacity() : 1,
                compute(Property.OVERFLOW, style -> style.effects().hidesOverflow(), value -> !value.isKeyword("visible")));
    }

    private Effects.Radius radius(Value value) {
        Value.Pair radius = (Value.Pair) value;
        return new Effects.Radius(notNegative(radius.x()), notNegative(radius.y()));
    }

    private List<Effects.Shadow> shadows(Value value) {
        if (!(value instanceof Value.Shadows(List<Value.Shadow> written))) {
            return List.of();
        }
        return written.stream().map(shadow -> new Effects.Shadow(shadow.inside(), size(shadow.x()).toPx(0),
                size(shadow.y()).toPx(0), notNegative(shadow.blur()).toPx(0), size(shadow.spread()).toPx(0),
                shadow.color() == null ? (Integer) color : colorOrTransparent(shadow.color()))).toList();
    }

    private Value background(Property property, Value initial) {
        return isInitial(property) || values.get(property).isKeyword("inherit") ? initial : values.get(property);
    }

    /** Adds the lines of this element to those around it, which go on here whatever this element asks for. */
    private List<Decoration> decorations(TextFont font, List<Decoration> fromParent) {
        List<Decoration> decorations = new ArrayList<>(fromParent);
        if (values.get(Property.TEXT_DECORATION_LINE) instanceof Value.Keyword(String names)
                && !Set.of("none", "initial", "inherit", "unset").contains(names)) {
            Decoration.Line line = compute(Property.TEXT_DECORATION_STYLE, style -> Decoration.Line.SOLID,
                    value -> keyword(value, Decoration.Line.class));
            Integer lineColor = isInitial(Property.TEXT_DECORATION_COLOR) ? (Integer) color
                    : colorOrTransparent(values.get(Property.TEXT_DECORATION_COLOR));
            for (String name : names.split(" ")) {
                Decoration decoration = new Decoration(
                        keyword(new Value.Keyword(name), Decoration.Position.class), line, lineColor, font);
                if (!decorations.contains(decoration)) {
                    decorations.add(decoration);
                }
            }
        }
        return List.copyOf(decorations);
    }

    private <T> T compute(Property property, Function<Style, T> part, Function<Value, T> convert) {
        Value value = values.get(property);
        if (value == null || value.isKeyword("unset")) {
            return part.apply(INHERITED.contains(property) ? parent : Style.INITIAL);
        }
        if (value.isKeyword("inherit")) {
            return part.apply(parent);
        }
        if (value.isKeyword("initial")) {
            return part.apply(Style.INITIAL);
        }
        return convert.apply(value);
    }

    private static <E extends Enum<E>> E keyword(Value value, Class<E> type) {
        return Enum.valueOf(type, ((Value.Keyword) value).name().toUpperCase(Locale.ROOT).replace('-', '_'));
    }

    private Size size(Value value) {
        return switch (value) {
            case Value.Length length -> new Size.Px(limit(toPx(length, fontSize, rootFontSize)));
            case Value.Percentage percentage -> new Size.Percentage(limit(percentage.amount()));
            case Value.Sum sum -> {
                double px = limit(toPx(sum, fontSize, rootFontSize));
                yield sum.percentage() == 0 ? new Size.Px(px) : new Size.Sum(px, limit(sum.percentage()), true);
            }
            default -> Size.AUTO;
        };
    }

    /** A size that the standard does not allow to be negative. Only a calculation can lead to one. */
    private Size notNegative(Value value) {
        return switch (size(value)) {
            case Size.Px(double amount) -> new Size.Px(Math.max(0, amount));
            case Size.Sum(double px, double percentage, boolean allowsNegative) -> new Size.Sum(px, percentage, false);
            case Size other -> other;
        };
    }

    /** The lengths in a sum, without its percentage. */
    private double toPx(Value.Sum sum, double em, double rem) {
        return sum.lengths().entrySet().stream()
                .mapToDouble(length -> toPx(new Value.Length(length.getValue(), length.getKey()), em, rem)).sum();
    }

    private double toPx(Value.Length length, double em, double rem) {
        return length.amount() * switch (length.unit()) {
            case PX -> 1;
            case EM -> em;
            case REM -> rem;
            case VW -> viewport.width() / 100;
            case VH -> viewport.height() / 100;
        };
    }

    private static double limit(double size) {
        return Math.clamp(size, -MAX_SIZE, MAX_SIZE);
    }

    private Border border(Property width, Property line, Property borderColor, Function<Style, Border> side) {
        Border.Line computedLine =
                compute(line, style -> side.apply(style).line(), value -> keyword(value, Border.Line.class));
        boolean visible = computedLine != Border.Line.NONE && computedLine != Border.Line.HIDDEN;
        // Without a width of its own, a visible border is as wide as the keyword "medium".
        int computedWidth = isInitial(width) ? BORDER_WIDTHS.get("medium")
                : compute(width, style -> side.apply(style).width(), this::borderWidth);
        Integer computedColor = isInitial(borderColor) ? (Integer) color
                : compute(borderColor, style -> side.apply(style).color(), this::colorOrTransparent);
        return new Border(visible ? computedWidth : 0, computedLine, computedColor);
    }

    private boolean isInitial(Property property) {
        Value value = values.get(property);
        return value == null || value.isKeyword("initial") || value.isKeyword("unset");
    }

    /** Borders are whole pixels wide, and never disappear because they are thin. */
    private int borderWidth(Value value) {
        if (value instanceof Value.Keyword keyword) {
            return BORDER_WIDTHS.get(keyword.name());
        }
        double width = notNegative(value).toPx(0);
        return width > 0 && width < 1 ? 1 : (int) width;
    }

    private Integer colorOrTransparent(Value value) {
        if (value instanceof Value.Color written) {
            return written.rgb();
        }
        return value.isKeyword("currentcolor") ? (Integer) color : null;
    }

    private double fontSize(Value value, double rem) {
        return switch (value) {
            case Value.Length length -> toPx(length, parent.fontSize(), rem);
            case Value.Percentage percentage -> percentage.amount() / 100 * parent.fontSize();
            case Value.Sum sum -> Math.max(0,
                    toPx(sum, parent.fontSize(), rem) + sum.percentage() / 100 * parent.fontSize());
            case Value.Keyword(String name) when name.equals("larger") -> parent.fontSize() * 1.2;
            case Value.Keyword(String name) when name.equals("smaller") -> parent.fontSize() / 1.2;
            case Value.Keyword(String name) -> FONT_SIZES.get(name);
            default -> throw new IllegalArgumentException("Not a font size: " + value);
        };
    }

    private int fontWeight(Value value) {
        int inherited = parent.fontWeight();
        return switch (value) {
            case Value.Number number -> (int) number.amount();
            case Value.Keyword(String name) when name.equals("bolder") ->
                    inherited < 350 ? 400 : inherited < 550 ? 700 : Math.max(900, inherited);
            case Value.Keyword(String name) when name.equals("lighter") ->
                    inherited < 550 ? Math.min(100, inherited) : inherited < 750 ? 400 : 700;
            default -> value.isKeyword("bold") ? 700 : 400;
        };
    }

    private LineHeight lineHeight(Value value) {
        return switch (value) {
            case Value.Number number -> new LineHeight.Factor(Math.min(number.amount(), MAX_SIZE));
            case Value.Keyword normal -> new LineHeight.Normal();
            default -> new LineHeight.Px(notNegative(value).toPx(fontSize));
        };
    }
}
