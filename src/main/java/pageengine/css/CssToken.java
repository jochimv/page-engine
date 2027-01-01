package pageengine.css;

/**
 * One token. An ID is a {@code #name} that can be an id selector; a HASH, such as {@code #1a2}, can only be a color.
 *
 * @param text the name, the text of a string, or the sign itself
 * @param number the value of a number, percentage or dimension
 * @param unit the unit of a dimension in lower case
 */
public record CssToken(Type type, String text, double number, String unit) {

    public enum Type {
        IDENT, FUNCTION, AT_KEYWORD, ID, HASH, STRING, BAD_STRING, URL, NUMBER, PERCENTAGE, DIMENSION, SPACE, SIGN
    }

    static CssToken of(Type type, String text) {
        return new CssToken(type, text, 0, "");
    }

    boolean is(Type expected) {
        return type == expected;
    }

    boolean isSign(String sign) {
        return type == Type.SIGN && text.equals(sign);
    }

    boolean isIdent(String name) {
        return type == Type.IDENT && text.equalsIgnoreCase(name);
    }

    /** The bracket that ends what this token starts, or null if it starts nothing. */
    String closingBracket() {
        if (type == Type.FUNCTION || isSign("(")) {
            return ")";
        }
        if (isSign("[")) {
            return "]";
        }
        return isSign("{") ? "}" : null;
    }
}
