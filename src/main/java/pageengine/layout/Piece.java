package pageengine.layout;

/** A part of a paragraph that stays in one line. */
sealed interface Piece {

    double width();

    /** Whether a line with nothing else in it takes up space. Elements without text, edges or margins do not. */
    boolean isVisible();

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

        boolean endsWithSpace() {
            return to > from && item.text().charAt(to - 1) == ' ';
        }

        Text withoutLastCharacter() {
            return new Text(item, positions, from, to - 1);
        }

        boolean isContinuedBy(Text next) {
            return item == next.item && to == next.from;
        }

        Text joinedWith(Text next) {
            return new Text(item, positions, from, next.to);
        }
    }

    /** @param width the left margin, border and padding */
    record Start(InlineItem.Start item, double width, boolean isVisible) implements Piece {
    }

    /** @param width the right margin, border and padding */
    record End(InlineItem.End item, double width, boolean isVisible) implements Piece {
    }
}
