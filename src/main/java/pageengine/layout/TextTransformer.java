package pageengine.layout;

import java.util.Locale;
import pageengine.style.TextStyle;

/** Changes letters to upper or lower case. Words can go on from one text to the next. */
final class TextTransformer {

    /** Signs inside of a word, as in "don't" and "e.g." */
    private static final String INSIDE_WORDS = "'.\u2019";

    private int previous = ' ';
    private int beforePrevious = ' ';

    String transform(String text, TextStyle.Transform transform) {
        StringBuilder capitalized = new StringBuilder(text.length());
        text.codePoints().forEach(c -> {
            capitalized.appendCodePoint(isInsideWord() ? c : Character.toTitleCase(c));
            beforePrevious = previous;
            previous = c;
        });
        return switch (transform) {
            case NONE -> text;
            case UPPERCASE -> text.toUpperCase(Locale.ROOT);
            case LOWERCASE -> text.toLowerCase(Locale.ROOT);
            case CAPITALIZE -> capitalized.toString();
        };
    }

    /** Whether the next character goes on with a word. */
    private boolean isInsideWord() {
        return isPartOfWord(previous) || INSIDE_WORDS.indexOf(previous) >= 0 && isPartOfWord(beforePrevious);
    }

    private static boolean isPartOfWord(int c) {
        return Character.isLetterOrDigit(c) || c == '_' || Character.getType(c) == Character.NON_SPACING_MARK;
    }

    void startNewWord() {
        previous = ' ';
    }
}
