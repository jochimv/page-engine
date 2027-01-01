package pageengine.html;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Replaces character references such as {@code &amp;} and {@code &#65;} with the characters they stand for. */
final class CharacterReferences {

    private static final Map<String, String> NAMED = load();
    private static final int LONGEST_NAME = NAMED.keySet().stream().mapToInt(String::length).max().orElseThrow();
    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private CharacterReferences() {
    }

    static String decode(String text, boolean inAttribute) {
        int ampersand = text.indexOf('&');
        if (ampersand < 0) {
            return text;
        }
        StringBuilder result = new StringBuilder(text.length());
        int copied = 0;
        while (ampersand >= 0) {
            result.append(text, copied, ampersand);
            copied = text.startsWith("&#", ampersand)
                    ? decodeNumber(text, ampersand, result)
                    : decodeName(text, ampersand, inAttribute, result);
            ampersand = text.indexOf('&', copied);
        }
        return result.append(text, copied, text.length()).toString();
    }

    /** Appends the character and returns the position after the reference. */
    private static int decodeNumber(String text, int start, StringBuilder result) {
        int position = start + 2;
        boolean hex = position < text.length() && (text.charAt(position) | 0x20) == 'x';
        if (hex) {
            position++;
        }
        int firstDigit = position;
        int codePoint = 0;
        while (position < text.length() && digit(text.charAt(position), hex) >= 0) {
            codePoint = Math.min(codePoint * (hex ? 16 : 10) + digit(text.charAt(position), hex), 0x110000);
            position++;
        }
        if (position == firstDigit) {
            result.append(text, start, position);
            return position;
        }
        result.append(character(codePoint));
        return position < text.length() && text.charAt(position) == ';' ? position + 1 : position;
    }

    private static int digit(char c, boolean hex) {
        return c < 128 ? Character.digit(c, hex ? 16 : 10) : -1;
    }

    private static String character(int codePoint) {
        if (codePoint == 0 || codePoint > 0x10FFFF || (codePoint >= 0xD800 && codePoint <= 0xDFFF)) {
            return "\uFFFD";
        }
        if (codePoint >= 0x80 && codePoint <= 0x9F) {
            String replacement = new String(new byte[] {(byte) codePoint}, WINDOWS_1252);
            return replacement.equals("\uFFFD") ? Character.toString(codePoint) : replacement;
        }
        return Character.toString(codePoint);
    }

    private static int decodeName(String text, int start, boolean inAttribute, StringBuilder result) {
        int nameStart = start + 1;
        for (int end = Math.min(text.length(), nameStart + LONGEST_NAME); end > nameStart; end--) {
            String characters = NAMED.get(text.substring(nameStart, end));
            if (characters != null) {
                if (inAttribute && text.charAt(end - 1) != ';' && continuesName(text, end)) {
                    break;
                }
                result.append(characters);
                return end;
            }
        }
        result.append('&');
        return nameStart;
    }

    /** In an attribute such as {@code href="?a=1&copy=2"} the ampersand does not start a reference. */
    private static boolean continuesName(String text, int position) {
        return position < text.length()
                && (text.charAt(position) == '=' || digit(text.charAt(position), false) >= 0
                        || HtmlTokenizer.isLetter(text.charAt(position)));
    }

    private static Map<String, String> load() {
        Map<String, String> references = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                CharacterReferences.class.getResourceAsStream("character-references.txt"), StandardCharsets.UTF_8))) {
            reader.lines().filter(line -> !line.startsWith("#")).forEach(line -> {
                String[] parts = line.split(" ");
                StringBuilder characters = new StringBuilder();
                for (int i = 1; i < parts.length; i++) {
                    characters.appendCodePoint(Integer.parseInt(parts[i], 16));
                }
                references.put(parts[0], characters.toString());
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return references;
    }
}
