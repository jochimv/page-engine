package pageengine.html;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HtmlTokenizerTest {

    @Test
    void readsTagsAndText() {
        assertTokens("<P>one</P >", "<p>", "one", "</p>");
    }

    @Test
    void readsAttributesWithAndWithoutQuotes() {
        assertTokens("<p ID=a class = \"b c\" title='>' hidden/>", "<p id=a class=b c title=> hidden=>");
    }

    @Test
    void keepsTheFirstOfTwoEqualAttributes() {
        assertTokens("<p id=a id=b>", "<p id=a>");
    }

    @Test
    void leavesOutCommentsAndDoctype() {
        assertTokens("<!DOCTYPE html>a<!-- <b> -- > -->b<!-->c<!--->d<!-- x --!>e<?php ?>f</ x>g",
                "a", "b", "c", "d", "e", "f", "g");
    }

    @Test
    void endsCommentsOnlyAtTwoDashes() {
        assertTokens("<!--a->b--c-- >d-->e", "e");
        assertTokens("<!--!>a-->b<!---->c<!----!>d", "b", "c", "d");
    }

    @Test
    void readsTagsUpToTheVeryEnd() {
        assertTokens("<p>", "<p>");
        assertTokens("</p>", "</p>");
        assertTokens("<p a>", "<p a=>");
        assertTokens("<p a=b>", "<p a=b>");
        assertTokens("<Z><z/>", "<z>", "<z>");
        assertTokens("</", "</");
    }

    @Test
    void readsAnUnfinishedCommentToTheEnd() {
        assertTokens("a<!-- b <p>", "a");
    }

    @Test
    void treatsALoneLessThanSignAsText() {
        assertTokens("1 < 2 <3<", "1 < 2 <3<");
    }

    @Test
    void dropsATagThatTheEndOfThePageCutsOff() {
        assertTokens("a<p class=", "a");
        assertTokens("a<p class='x>b", "a");
    }

    @Test
    void readsStyleAsTextUpToItsEndTag() {
        assertTokens("<style>a > b &amp; </styles> <p></STYLE>x",
                "<style>", "a > b &amp; </styles> <p>", "</style>", "x");
        assertTokens("<title>a &amp; <b></title>", "<title>", "a & <b>", "</title>");
    }

    @Test
    void replacesNamedReferences() {
        assertTokens("&lt;&eacute;&nbsp;&amp&copy2&hellip;&notin;", "<\u00e9\u00a0&\u00a92\u2026\u2209");
        assertTokens("a & b &unknown; &;", "a & b &unknown; &;");
    }

    @Test
    void replacesNumericReferences() {
        assertTokens("&#65;&#x42;&#X43 &#128512;", "ABC \ud83d\ude00");
        assertTokens("&#150;&#0;&#xD800;&#99999999999;", "\u2013\ufffd\ufffd\ufffd");
        assertTokens("&#;&#x;&#xg;", "&#;&#x;&#xg;");
        assertTokens("&#x80;&#x81;&#x9f;&#xA0;&#xdfff;&#xe000;&#x10ffff;&#x110000;",
                "\u20ac\u0081\u0178\u00a0\ufffd\ue000\udbff\udfff\ufffd");
    }

    @Test
    void keepsAmpersandsInAddresses() {
        assertTokens("<a href='?a=1&copy=2&amp;b&lt'>", "<a href=?a=1&copy=2&b<>");
        assertTokens("<a href='&copy1&copyx&copy;x&copy/'>", "<a href=&copy1&copyx\u00a9x\u00a9/>");
    }

    private static void assertTokens(String source, String... expected) {
        HtmlTokenizer tokenizer = new HtmlTokenizer(source);
        List<String> actual = new ArrayList<>();
        for (Token token = tokenizer.next(); token != null; token = tokenizer.next()) {
            actual.add(switch (token) {
                case Token.Characters characters -> characters.text();
                case Token.EndTag tag -> "</" + tag.name() + ">";
                case Token.StartTag tag -> {
                    StringBuilder text = new StringBuilder("<" + tag.name());
                    tag.attributes().forEach((name, value) -> text.append(' ').append(name).append('=').append(value));
                    yield text.append('>').toString();
                }
            });
        }
        assertEquals(List.of(expected), actual);
    }
}
