package pageengine.css;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class DeclarationParserTest {

    @Test
    void readsSizes() {
        assertDeclarations("width: 10px", "width 10.0px");
        assertDeclarations("WIDTH: 1.5EM", "width 1.5em");
        assertDeclarations("height: 50%", "height 50.0%");
        assertDeclarations("margin-left: -5px", "margin-left -5.0px");
        assertDeclarations("margin-top: AUTO", "margin-top auto");
        assertDeclarations("padding-top: 0", "padding-top 0.0px");
        assertDeclarations("line-height: 1.5", "line-height 1.5");
        assertDeclarations("width: 3pt", "width 4.0px");
        assertDeclarations("min-width: 2REM", "min-width 2.0rem");
        assertDeclarations("min-height: 1vw", "min-height 1.0vw");
        assertDeclarations("max-height: 1vh", "max-height 1.0vh");
        assertDeclarations("max-width: none", "max-width none");
    }

    @Test
    void dropsValuesThatAreNotAllowed() {
        for (String declaration : List.of("width: -1px", "width: 10", "width: 10ex", "width: 1px 2px", "width:", "width: red",
                "padding: auto", "padding: -1px", "padding: 1px 1px 1px 1px 1px", "border-top-width: 10%", "font-size: -1em",
                "display: flex", "font-weight: 0", "font-weight: heavy", "text-align: middle", "margin: 1px inherit",
                "color: transparent", "float: left", "max-width: auto", "min-width: none", "max-height: -1px", "box-sizing: padding-box",
                "line-height: -1", "border: 1px 2px", "border: solid inherit",
                "width: 1px !significant", "width: !important")) {
            assertDeclarations(declaration, "");
        }
    }

    @Test
    void readsValuesAtTheLimits() {
        assertDeclarations("font-weight: 1", "font-weight 1.0");
        assertDeclarations("font-weight: 1000", "font-weight 1000.0");
        assertDeclarations("font-weight: 1001", "");
        assertDeclarations("width: 0%", "width 0.0%");
        assertDeclarations("width: 0em", "width 0.0em");
        assertDeclarations("width: -1%", "");
        assertDeclarations("line-height: 0", "line-height 0.0");
    }

    @Test
    void readsColors() {
        assertDeclarations("color: Red", "color #ff0000");
        assertDeclarations("color: #1aF", "color #11aaff");
        assertDeclarations("color: #a0b1c2", "color #a0b1c2");
        assertDeclarations("color: rgb(1, 2,300)", "color #0102ff");
        assertDeclarations("color: RGB(100%, 50%, -5%)", "color #ff8000");
        assertDeclarations("color: rgb(1 2 3)", "color #010203");
        for (String color : List.of("#01020333", "rgba(1, 2, 3, 0.2)", "rgb(1,2,3,20%)", "rgb(1 2 3 / .2)", "rgba(1 2 3/20%)")) {
            assertDeclarations("color: " + color, "color #cc010203");
        }
        assertDeclarations("background-color: transparent", "background-color transparent");
        for (String color : List.of("rgb()", "rgb(,,)", "rgb(1,2,3,x)", "rgb(1 2,3)", "rgb(1 2 3 4)", "rgb(1/2 3 4)",
                "#12", "#12345", "#ggg", "rgb(1,2)", "rgb(1,2,3,4,5)", "rgb(1,2%,3)", "rgb(a,b,c)", "nocolor")) {
            assertDeclarations("color: " + color, "");
        }
    }

    @Test
    void spreadsValuesOverTheSides() {
        assertDeclarations("margin: 1px", "margin-top 1.0px, margin-right 1.0px, margin-bottom 1.0px, margin-left 1.0px");
        assertDeclarations("margin: 1px 2px", "margin-top 1.0px, margin-right 2.0px, margin-bottom 1.0px, margin-left 2.0px");
        assertDeclarations("padding: 1px 2px 3px",
                "padding-top 1.0px, padding-right 2.0px, padding-bottom 3.0px, padding-left 2.0px");
        assertDeclarations("border-style: solid none dotted double", "border-top-style solid, border-right-style none, "
                + "border-bottom-style dotted, border-left-style double");
        assertDeclarations("margin: inherit",
                "margin-top inherit, margin-right inherit, margin-bottom inherit, margin-left inherit");
    }

    @Test
    void readsBorderPartsInAnyOrder() {
        assertDeclarations("border-top: red solid 2px",
                "border-top-width 2.0px, border-top-style solid, border-top-color #ff0000");
        assertDeclarations("border-left: dashed",
                "border-left-width initial, border-left-style dashed, border-left-color initial");
        assertEquals(12, parse("border: thin solid rgb(1, 2, 3)").size());
    }

    @Test
    void readsTextDecorations() {
        assertDeclarations("text-decoration: red underline dotted overline", "text-decoration-color #ff0000, "
                + "text-decoration-style dotted, text-decoration-line underline overline");
        assertDeclarations("text-decoration: none", "text-decoration-style initial, text-decoration-color initial, "
                + "text-decoration-line none");
        assertDeclarations("text-decoration: inherit", "text-decoration-style inherit, text-decoration-color inherit, "
                + "text-decoration-line inherit");
        assertDeclarations("text-decoration-line: underline line-through", "text-decoration-line underline line-through");
        for (String value : List.of("none underline", "underline underline", "red blue", "underline 1px", "dotted inherit")) {
            assertDeclarations("text-decoration: " + value, "");
        }
        assertDeclarations("text-decoration-line: underline red", "");
        assertDeclarations("word-wrap: break-word", "overflow-wrap break-word");
    }

    @Test
    void calculates() {
        assertDeclarations("width: calc(1px + 2px)", "width {PX=3.0} 0.0%");
        assertDeclarations("width: CALC( 50% - 2 * ( 1em + 3px ) )", "width {PX=-6.0, EM=-2.0} 50.0%");
        assertDeclarations("width: calc(1em / 4 * 2 - -1em)", "width {EM=1.5} 0.0%");
        assertDeclarations("width: calc(calc(1vw) + 10% - 5%)", "width {VW=1.0} 5.0%");
        assertDeclarations("line-height: calc(1 + 2 / 4)", "line-height 1.5");
        assertDeclarations("margin: calc(1px) 2px calc(1px)", "margin-top {PX=1.0} 0.0%, margin-right 2.0px, "
                + "margin-bottom {PX=1.0} 0.0%, margin-left 2.0px");
        for (String value : List.of("1px +2px", "1px+ 2px", "1px 2px", "1 + 1px", "1px * 1px", "1px / 0", "1 / 1px", "", "1px +",
                "3", "red", "1px) (2px")) {
            assertDeclarations("width: calc(" + value + ")", "");
        }
        assertDeclarations("width: calc(" + "(".repeat(50_000), "");
        assertDeclarations("border-top-width: calc(1px + 1%)", "");
    }

    @Test
    void readsGeneratedText() {
        assertDeclarations("content: 'a' \"b\"", "content 'ab'");
        assertDeclarations("content: none", "content none");
        assertDeclarations("content: a", "");
        assertDeclarations("content: 'a' none", "");
    }

    @Test
    void readsImportant() {
        assertEquals(List.of(new Declaration.Known(Property.WIDTH, new Value.Length(1, Unit.PX), true)), parse("width: 1px ! IMPORTANT"));
    }

    private static void assertDeclarations(String written, String expected) {
        assertEquals(expected,
                parse(written).stream().map(DeclarationParserTest::write).collect(Collectors.joining(", ")), written);
    }

    private static List<Declaration> parse(String written) {
        String[] parts = written.split(":", 2);
        return DeclarationParser.parse(parts[0], CssTokenizer.tokenize(parts[1]));
    }

    private static String write(Declaration written) {
        Declaration.Known declaration = (Declaration.Known) written;
        return declaration.property().name().toLowerCase(Locale.ROOT).replace('_', '-') + " "
                + switch (declaration.value()) {
                    case Value.Keyword keyword -> keyword.name();
                    case Value.Length length -> length.amount() + length.unit().name().toLowerCase(Locale.ROOT);
                    case Value.Sum sum -> sum.lengths() + " " + sum.percentage() + "%";
                    case Value.Text text -> "'" + text.text() + "'";
                    case Value.Percentage percentage -> percentage.amount() + "%";
                    case Value.Number number -> String.valueOf(number.amount());
                    case Value.Color color -> "#%06x".formatted(color.rgb());
                };
    }
}
