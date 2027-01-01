package pageengine.html;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Splits the source of a page into tags and text. Comments and the doctype are left out. */
final class HtmlTokenizer {

    private static final Set<String> RAW_TEXT = Set.of("script", "style", "xmp", "iframe", "noembed", "noframes");
    private static final Set<String> TEXT_WITH_REFERENCES = Set.of("title", "textarea");

    private final String source;
    private int position;
    /** The element whose text is read up to its end tag, without looking for other tags. */
    private String textOnlyElement;

    HtmlTokenizer(String source) {
        this.source = source.replace("\r\n", "\n").replace('\r', '\n').replace("\0", "");
    }

    /** Returns null at the end of the page. */
    Token next() {
        if (textOnlyElement != null) {
            String element = textOnlyElement;
            textOnlyElement = null;
            int end = findEndTag(element);
            if (end > position) {
                String text = readUntil(end);
                return new Token.Characters(
                        RAW_TEXT.contains(element) ? text : CharacterReferences.decode(text, false));
            }
        }
        while (position < source.length()) {
            if (!atMarkup(position)) {
                return new Token.Characters(CharacterReferences.decode(readUntil(findMarkup(position + 1)), false));
            }
            char c = source.charAt(position + 1);
            if (isLetter(c)) {
                position++;
                return readStartTag();
            }
            if (c == '/' && position + 2 < source.length() && isLetter(source.charAt(position + 2))) {
                position += 2;
                return readEndTag();
            }
            skipComment();
        }
        return null;
    }

    static boolean isLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    static boolean isSpace(char c) {
        return c == ' ' || c == '\n' || c == '\t' || c == '\f' || c == '\r';
    }

    private boolean atMarkup(int index) {
        if (source.charAt(index) != '<' || index + 1 >= source.length()) {
            return false;
        }
        char c = source.charAt(index + 1);
        return isLetter(c) || c == '!' || c == '?' || (c == '/' && index + 2 < source.length());
    }

    private int findMarkup(int from) {
        int index = from;
        while (index < source.length() && !atMarkup(index)) {
            index++;
        }
        return index;
    }

    private String readUntil(int end) {
        String text = source.substring(position, end);
        position = end;
        return text;
    }

    private int findEndTag(String name) {
        int index = source.indexOf("</", position);
        while (index >= 0) {
            int afterName = index + 2 + name.length();
            if (source.regionMatches(true, index + 2, name, 0, name.length())
                    && (afterName >= source.length() || endsTagName(source.charAt(afterName)))) {
                return index;
            }
            index = source.indexOf("</", index + 2);
        }
        return source.length();
    }

    /** Skips comments, the doctype, and everything else that starts like them. */
    private void skipComment() {
        int end = source.indexOf('>', position);
        if (source.startsWith("<!--", position)) {
            // The two dashes at the start may also belong to the end, as in "<!-->" and "<!--->".
            int content = position + 2;
            while (end >= 0 && !endsComment(content, end)) {
                end = source.indexOf('>', end + 1);
            }
        }
        position = end < 0 ? source.length() : end + 1;
    }

    private boolean endsComment(int content, int end) {
        return (end >= content + 2 && source.startsWith("--", end - 2))
                || (end >= content + 5 && source.startsWith("--!", end - 3));
    }

    private Token readStartTag() {
        String name = readTagName();
        Map<String, String> attributes = readAttributes();
        if (attributes == null) {
            return null;
        }
        if (RAW_TEXT.contains(name) || TEXT_WITH_REFERENCES.contains(name)) {
            textOnlyElement = name;
        }
        return new Token.StartTag(name, attributes);
    }

    private Token readEndTag() {
        String name = readTagName();
        return readAttributes() == null ? null : new Token.EndTag(name);
    }

    private String readTagName() {
        int end = position;
        while (end < source.length() && !endsTagName(source.charAt(end))) {
            end++;
        }
        return readUntil(end).toLowerCase(Locale.ROOT);
    }

    private static boolean endsTagName(char c) {
        return isSpace(c) || c == '/' || c == '>';
    }

    /** Reads up to the end of the tag. Returns null if the page ends before the tag does; such a tag does not count. */
    private Map<String, String> readAttributes() {
        Map<String, String> attributes = new LinkedHashMap<>();
        while (true) {
            while (position < source.length() && (isSpace(source.charAt(position)) || source.charAt(position) == '/')) {
                position++;
            }
            if (position >= source.length()) {
                return null;
            }
            if (source.charAt(position) == '>') {
                position++;
                return attributes;
            }
            String name = readAttributeName();
            skipSpace();
            String value = "";
            if (position < source.length() && source.charAt(position) == '=') {
                position++;
                skipSpace();
                value = readAttributeValue();
            }
            attributes.putIfAbsent(name, value);
        }
    }

    private String readAttributeName() {
        int end = position + 1;
        while (end < source.length() && !endsTagName(source.charAt(end)) && source.charAt(end) != '=') {
            end++;
        }
        return readUntil(end).toLowerCase(Locale.ROOT);
    }

    private String readAttributeValue() {
        if (position >= source.length()) {
            return "";
        }
        char quote = source.charAt(position);
        int end;
        if (quote == '"' || quote == '\'') {
            position++;
            end = source.indexOf(quote, position);
            String value = readUntil(end < 0 ? source.length() : end);
            position = Math.min(position + 1, source.length());
            return CharacterReferences.decode(value, true);
        }
        end = position;
        while (end < source.length() && !isSpace(source.charAt(end)) && source.charAt(end) != '>') {
            end++;
        }
        return CharacterReferences.decode(readUntil(end), true);
    }

    private void skipSpace() {
        while (position < source.length() && isSpace(source.charAt(position))) {
            position++;
        }
    }
}
