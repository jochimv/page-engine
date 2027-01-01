package pageengine.layout;

import pageengine.style.TextStyle;

/** A part of a paragraph that stays in one line. */
sealed interface Piece {

    double width();

    /** Whether a line with nothing else in it takes up space. Elements without text, edges or margins do not. */
    boolean isVisible();

    /** Whether this is something in the line that is not text, so that a space before it is not at the end. */
    default boolean isAtom() {
        return this instanceof Tab || this instanceof Box || this instanceof Symbol;
    }

    /**
     * A range of a text.
     *
     * @param positions where each character of the whole text starts, and where the last one ends
     */
    record Text(InlineItem.Text item, double[] positions, int from, int to) implements Piece {

        @Override
        public double width() {
            return positions[to] - positions[from];
        }

        @Override
        public boolean isVisible() {
            return true;
        }

        private TextStyle style() {
            return item.style().text();
        }

        /** This text without the spaces at its end that need no room, because the line can end before them. */
        Text withoutSpaceAtEnd() {
            int end = to;
            if (style().whiteSpace() != TextStyle.WhiteSpace.PRE) {
                while (end > from && item.text().charAt(end - 1) == ' ') {
                    end--;
                }
            }
            return part(from, end);
        }

        boolean keepsSpaces() {
            return style().whiteSpace().keepsSpaces();
        }

        boolean canBreakAnywhere() {
            return style().breaksWords() && style().whiteSpace().wraps();
        }

        /** The end of the characters that fit, but never in the middle of a character that needs two. */
        int endOfWhatFits(double width) {
            int end = from;
            while (end < to && positions[end + 1] - positions[from] <= width) {
                end++;
            }
            return end < to && Character.isLowSurrogate(item.text().charAt(end)) ? end - 1 : end;
        }

        Text part(int newFrom, int newTo) {
            return new Text(item, positions, newFrom, newTo);
        }

        boolean isContinuedBy(Text next) {
            return item == next.item && to == next.from;
        }

        Text joinedWith(Text next) {
            return part(from, next.to);
        }
    }

    /**
     * A kept tab, which moves the text after it to the next stop.
     *
     * @param width zero until the tab has its place in a line
     */
    record Tab(InlineItem.Text item, double width) implements Piece {

        private static final int SPACES_BETWEEN_STOPS = 8;

        @Override
        public boolean isVisible() {
            return true;
        }

        /** @param x the distance from the start of the line */
        Tab placedAt(double x) {
            double space = item.style().font().positions(" ")[1];
            double distance = SPACES_BETWEEN_STOPS * space;
            if (distance <= 0) {
                return this;
            }
            double toNextStop = distance - x % distance;
            return new Tab(item, toNextStop < space / 2 ? toNextStop + distance : toNextStop);
        }
    }

    /** @param width with the margins */
    record Box(InlineItem.Box item, double width) implements Piece {

        @Override
        public boolean isVisible() {
            return true;
        }
    }

    record Symbol(InlineItem.Symbol item, double width) implements Piece {

        @Override
        public boolean isVisible() {
            return true;
        }
    }

    /** @param width the left margin, border and padding */
    record Start(InlineItem.Start item, double width, boolean isVisible) implements Piece {
    }

    /** @param width the right margin, border and padding */
    record End(InlineItem.End item, double width, boolean isVisible) implements Piece {
    }
}
