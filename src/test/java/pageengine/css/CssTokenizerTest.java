package pageengine.css;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class CssTokenizerTest {

    @Test
    void readsARule() {
        assertTokens("p.a>#b{color:red}",
                "IDENT p, SIGN ., IDENT a, SIGN >, ID b, SIGN {, IDENT color, SIGN :, IDENT red, SIGN }");
    }

    @Test
    void readsNumbers() {
        assertTokens("1 -2.5px +.5EM 10% 1e3 1e-1px 1.x",
                "NUMBER 1.0, SPACE, DIMENSION -2.5px, SPACE, DIMENSION 0.5em, SPACE, PERCENTAGE 10.0%, SPACE, "
                        + "NUMBER 1000.0, SPACE, DIMENSION 0.1px, SPACE, NUMBER 1.0, SIGN ., IDENT x");
    }

    @Test
    void readsNamesWithDashesAndEscapes() {
        assertTokens("-a --b -1 - a\\31 b \\{ \\0", "IDENT -a, SPACE, IDENT --b, SPACE, NUMBER -1.0, SPACE, SIGN -, "
                + "SPACE, IDENT a1b, SPACE, IDENT {, SPACE, IDENT \ufffd");
    }

    @Test
    void readsEscapesWithUpToSixDigits() {
        assertTokens("\\0000411 \\41 1 \\10FFFF \\110000 \\D800 a\\", "IDENT A1, SPACE, IDENT A1, SPACE, IDENT \uDBFF\uDFFF"
                + "\uFFFD\uFFFDa, SIGN \\");
        assertTokens("'\\7a\\'' #\\31 a", "STRING z', SPACE, ID 1a");
    }

    @Test
    void leavesOutComments() {
        assertTokens("a/* b */c/* d", "IDENT a, IDENT c");
    }

    @Test
    void readsStrings() {
        assertTokens("'a\"\\'b' \"c\\\nd\" 'e", "STRING a\"'b, SPACE, STRING cd, SPACE, STRING e");
        assertTokens("'a\nb", "BAD_STRING, SPACE, IDENT b");
    }

    @Test
    void readsAddresses() {
        assertTokens("url( a;b\\)} ) url('x') url(", "URL a;b)}, SPACE, FUNCTION url, STRING x, SIGN ), SPACE, URL");
        assertTokens("url( a/b.css ) url(a\\)b) url(a b) url(a'b')", "URL a/b.css, SPACE, URL a)b, SPACE, URL, SPACE, URL");
        assertTokens("url(a)b URL( \"x\" )", "URL a, IDENT b, SPACE, FUNCTION URL, SPACE, STRING x, SPACE, SIGN )");
    }

    @Test
    void readsAtKeywordsAndFunctions() {
        assertTokens("@media rgb(<!---->#1a", "AT_KEYWORD media, SPACE, FUNCTION rgb, SIGN <!--, SIGN -->, HASH 1a");
    }

    private static void assertTokens(String source, String expected) {
        List<CssToken> tokens = CssTokenizer.tokenize(source);
        assertEquals(expected, tokens.stream().map(CssTokenizerTest::write).collect(Collectors.joining(", ")));
    }

    private static String write(CssToken token) {
        return switch (token.type()) {
            case NUMBER, PERCENTAGE, DIMENSION -> token.type() + " " + token.number() + token.unit();
            default -> (token.type() + " " + token.text()).strip();
        };
    }
}
