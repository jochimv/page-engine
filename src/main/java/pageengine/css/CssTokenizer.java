package pageengine.css;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import pageengine.css.CssToken.Type;

/** Splits CSS into tokens, as described in the standard "CSS Syntax". Comments are left out. */
final class CssTokenizer {

    private static final int END = -1;

    private final String source;
    private int position;

    private CssTokenizer(String source) {
        this.source = source.replace("\r\n", "\n").replace('\r', '\n').replace('\f', '\n').replace('\0', '\uFFFD');
    }

    static List<CssToken> tokenize(String source) {
        CssTokenizer tokenizer = new CssTokenizer(source);
        List<CssToken> tokens = new ArrayList<>();
        while (tokenizer.skipComments()) {
            tokens.add(tokenizer.next());
        }
        return tokens;
    }

    /** Returns false at the end of the source. */
    private boolean skipComments() {
        while (source.startsWith("/*", position)) {
            int end = source.indexOf("*/", position + 2);
            position = end < 0 ? source.length() : end + 2;
        }
        return position < source.length();
    }

    private CssToken next() {
        int c = peek(0);
        if (isSpace(c)) {
            skipSpace();
            return CssToken.of(Type.SPACE, " ");
        }
        if (c == '"' || c == '\'') {
            return readString();
        }
        if (startsNumber()) {
            return readNumber();
        }
        if (source.startsWith("<!--", position)) {
            return readSign("<!--");
        }
        if (source.startsWith("-->", position)) {
            return readSign("-->");
        }
        if (startsName(0)) {
            return readIdentLike();
        }
        if (c == '#' && (isNamePart(peek(1)) || isEscape(1))) {
            Type type = startsName(1) ? Type.ID : Type.HASH;
            position++;
            return CssToken.of(type, readName());
        }
        if (c == '@' && startsName(1)) {
            position++;
            return CssToken.of(Type.AT_KEYWORD, readName());
        }
        return readSign(String.valueOf((char) c));
    }

    private CssToken readSign(String sign) {
        position += sign.length();
        return CssToken.of(Type.SIGN, sign);
    }

    private CssToken readString() {
        char quote = source.charAt(position++);
        StringBuilder text = new StringBuilder();
        while (position < source.length()) {
            char c = source.charAt(position);
            if (c == '\n') {
                return CssToken.of(Type.BAD_STRING, "");
            }
            if (c == '\\' && peek(1) == '\n') {
                position += 2;
            } else if (isEscape(0)) {
                text.appendCodePoint(readEscape());
            } else {
                position++;
                if (c == quote) {
                    break;
                }
                text.append(c);
            }
        }
        return CssToken.of(Type.STRING, text.toString());
    }

    private CssToken readNumber() {
        int start = position;
        if (peek(0) == '+' || peek(0) == '-') {
            position++;
        }
        skipDigits();
        if (peek(0) == '.' && isDigit(peek(1))) {
            position++;
            skipDigits();
        }
        boolean signedExponent = (peek(1) == '+' || peek(1) == '-') && isDigit(peek(2));
        if ((peek(0) == 'e' || peek(0) == 'E') && (isDigit(peek(1)) || signedExponent)) {
            position += 2;
            skipDigits();
        }
        String text = source.substring(start, position);
        double number = Double.parseDouble(text);
        if (peek(0) == '%') {
            position++;
            return new CssToken(Type.PERCENTAGE, text, number, "%");
        }
        if (startsName(0)) {
            return new CssToken(Type.DIMENSION, text, number, readName().toLowerCase(Locale.ROOT));
        }
        return new CssToken(Type.NUMBER, text, number, "");
    }

    private CssToken readIdentLike() {
        String name = readName();
        if (peek(0) != '(') {
            return CssToken.of(Type.IDENT, name);
        }
        position++;
        if (name.equalsIgnoreCase("url")) {
            int start = position;
            skipSpace();
            if (peek(0) != '"' && peek(0) != '\'') {
                return readUrl();
            }
            CssToken address = readString();
            skipSpace();
            if (address.is(Type.STRING) && peek(0) == ')') {
                position++;
                return CssToken.of(Type.URL, address.text());
            }
            position = start;
        }
        return CssToken.of(Type.FUNCTION, name);
    }

    /** Reads an address without quotes. It is empty if there is something in it that needs quotes. */
    private CssToken readUrl() {
        StringBuilder address = new StringBuilder();
        boolean valid = true;
        while (position < source.length() && peek(0) != ')') {
            if (isEscape(0)) {
                address.appendCodePoint(readEscape());
            } else if (isSpace(peek(0))) {
                skipSpace();
                valid &= peek(0) == ')' || position == source.length();
            } else {
                valid &= "\"'(\\".indexOf(peek(0)) < 0;
                address.append(source.charAt(position++));
            }
        }
        position = Math.min(position + 1, source.length());
        return CssToken.of(Type.URL, valid ? address.toString() : "");
    }

    private String readName() {
        StringBuilder name = new StringBuilder();
        while (true) {
            if (isEscape(0)) {
                name.appendCodePoint(readEscape());
            } else if (isNamePart(peek(0))) {
                name.append(source.charAt(position++));
            } else {
                return name.toString();
            }
        }
    }

    private int readEscape() {
        position++;
        int start = position;
        int codePoint = 0;
        while (position < start + 6 && Character.digit(asciiAt(position), 16) >= 0) {
            codePoint = codePoint * 16 + Character.digit(asciiAt(position), 16);
            position++;
        }
        if (position == start) {
            codePoint = source.codePointAt(position);
            position += Character.charCount(codePoint);
            return codePoint;
        }
        if (isSpace(peek(0))) {
            position++;
        }
        boolean valid = codePoint > 0 && codePoint <= 0x10FFFF && (codePoint < 0xD800 || codePoint > 0xDFFF);
        return valid ? codePoint : 0xFFFD;
    }

    private char asciiAt(int index) {
        return index < source.length() && source.charAt(index) < 128 ? source.charAt(index) : ' ';
    }

    private int peek(int offset) {
        return position + offset < source.length() ? source.charAt(position + offset) : END;
    }

    private void skipSpace() {
        while (isSpace(peek(0))) {
            position++;
        }
    }

    private void skipDigits() {
        while (isDigit(peek(0))) {
            position++;
        }
    }

    private boolean startsNumber() {
        int first = peek(0) == '+' || peek(0) == '-' ? 1 : 0;
        return isDigit(peek(first)) || (peek(first) == '.' && isDigit(peek(first + 1)));
    }

    private boolean startsName(int offset) {
        int first = peek(offset) == '-' ? offset + 1 : offset;
        return isNameStart(peek(first)) || isEscape(first) || (first > offset && peek(first) == '-');
    }

    private boolean isEscape(int offset) {
        return peek(offset) == '\\' && peek(offset + 1) != '\n' && peek(offset + 1) != END;
    }

    private static boolean isSpace(int c) {
        return c == ' ' || c == '\n' || c == '\t';
    }

    private static boolean isDigit(int c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isNameStart(int c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_' || c >= 128;
    }

    private static boolean isNamePart(int c) {
        return isNameStart(c) || isDigit(c) || c == '-';
    }
}
