package pageengine.layout;

/** Decides where a line may end: at spaces, and at some signs between words. */
final class LineBreaks {

    /** Stands for a block in the line. */
    static final char BOX = '\uFFFC';

    private static final char ZERO_WIDTH_SPACE = '\u200B';
    private static final char EM_DASH = '\u2014';
    /** A line may end after the hyphens, the dashes, the question mark and the ellipsis. */
    private static final String BREAK_AFTER = "-\u2010\u2013\u2014?\u2026";
    /** But not if one of these follows, because they belong to the word before them. */
    private static final String CLOSING = "!),./:;?]}\u2013\u2026\u201C\u201D\u00A0";
    private static final String CLOSING_AFTER_OTHERS_THAN_HYPHEN = "\"'-|";
    private static final String OPENING = "([{";
    /** Signs before which an opening bracket starts a new word. */
    private static final String BEFORE_OPENING = "!\"#%&)*+,-.:;=?\\]|}~\u2010\u2013\u2014\u2026";

    private static final String NEVER_BEFORE = CLOSING + "\"'%\u2019";
    private static final String NEVER_AFTER = OPENING + "\"'$\\\u2019\u201C\u2018\u00A0";

    private LineBreaks() {
    }

    /** The same as {@link #allowedBetween} for text whose words may be broken between all letters. */
    static boolean allowedInsideWords(char beforePrevious, char previous, char next) {
        boolean insideWord = previous != 0 && previous != ' ' && next != ' '
                && NEVER_BEFORE.indexOf(next) < 0 && NEVER_AFTER.indexOf(previous) < 0;
        return insideWord || allowedBetween(beforePrevious, previous, next);
    }

    /** Whether a line may end between two characters. Characters before the start of the paragraph are 0. */
    static boolean allowedBetween(char beforePrevious, char previous, char next) {
        if (next == ' ' || previous == 0) {
            return false;
        }
        if (previous == ' ' || previous == ZERO_WIDTH_SPACE) {
            return true;
        }
        if (next == BOX) {
            return OPENING.indexOf(previous) < 0 && previous != '\u00A0';
        }
        if (previous == BOX) {
            return CLOSING.indexOf(next) < 0;
        }
        if (next == EM_DASH) {
            return previous != EM_DASH && OPENING.indexOf(previous) < 0;
        }
        if (OPENING.indexOf(next) >= 0) {
            return BEFORE_OPENING.indexOf(previous) >= 0;
        }
        if (BREAK_AFTER.indexOf(previous) < 0 || CLOSING.indexOf(next) >= 0) {
            return false;
        }
        if (previous != '-' && CLOSING_AFTER_OTHERS_THAN_HYPHEN.indexOf(next) >= 0) {
            return false;
        }
        return switch (previous) {
            // The sign in front of a negative number belongs to it.
            case '-' -> !Character.isDigit(next) || Character.isLetterOrDigit(beforePrevious);
            case '\u2010', '\u2013' -> beforePrevious != 0 && beforePrevious != ' ';
            default -> true;
        };
    }
}
