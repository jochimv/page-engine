package pageengine.style;

/**
 * How text is changed, broken into lines and aligned. All of it is inherited.
 *
 * @param letterSpacing what is added after every character, in pixels
 * @param breaksWords whether a word that is too long for a line may be broken anywhere
 * @param breaksAnywhere whether a line may end between any two letters
 */
public record TextStyle(Align align, Size indent, double letterSpacing, Transform transform, WhiteSpace whiteSpace,
        boolean breaksWords, boolean breaksAnywhere) {

    public enum Align {
        LEFT, RIGHT, CENTER, JUSTIFY
    }

    public enum Transform {
        NONE, UPPERCASE, LOWERCASE, CAPITALIZE
    }

    public enum WhiteSpace {
        NORMAL(false, false, true),
        NOWRAP(false, false, false),
        PRE(true, true, false),
        PRE_WRAP(true, true, true),
        PRE_LINE(false, true, true);

        private final boolean keepsSpaces;
        private final boolean keepsLineBreaks;
        private final boolean wraps;

        WhiteSpace(boolean keepsSpaces, boolean keepsLineBreaks, boolean wraps) {
            this.keepsSpaces = keepsSpaces;
            this.keepsLineBreaks = keepsLineBreaks;
            this.wraps = wraps;
        }

        public boolean keepsSpaces() {
            return keepsSpaces;
        }

        public boolean keepsLineBreaks() {
            return keepsLineBreaks;
        }

        /** Whether lines may end where the page does not say so. */
        public boolean wraps() {
            return wraps;
        }
    }

    static final TextStyle INITIAL =
            new TextStyle(Align.LEFT, Size.ZERO, 0, Transform.NONE, WhiteSpace.NORMAL, false, false);
}
