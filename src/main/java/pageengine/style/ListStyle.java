package pageengine.style;

/** @param inside whether the marker is part of the first line, instead of left of the list item */
public record ListStyle(Type type, boolean inside) {

    public enum Type {
        NONE, DISC, CIRCLE, SQUARE, DECIMAL, LOWER_ALPHA, UPPER_ALPHA, LOWER_LATIN, UPPER_LATIN, LOWER_ROMAN, UPPER_ROMAN;

        public boolean isSymbol() {
            return this == DISC || this == CIRCLE || this == SQUARE;
        }
    }

    static final ListStyle INITIAL = new ListStyle(Type.DISC, false);
}
