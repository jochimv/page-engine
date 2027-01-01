package pageengine.layout;

/** Decides where a line may end. */
final class LineBreaks {

    private static final char ZERO_WIDTH_SPACE = '\u200B';

    private LineBreaks() {
    }

    /** Whether a line may end between two characters. The character before them is 0 at the start of a paragraph. */
    static boolean allowedBetween(char beforePrevious, char previous, char next) {
        if (next == ' ') {
            return false;
        }
        if (previous == ' ' || previous == ZERO_WIDTH_SPACE) {
            return true;
        }
        return previous == '-' && Character.isLetterOrDigit(beforePrevious) && Character.isLetterOrDigit(next);
    }
}
