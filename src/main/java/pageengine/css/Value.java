package pageengine.css;

/** The value of a property as it was written. */
public sealed interface Value {

    default boolean isKeyword(String name) {
        return this instanceof Keyword keyword && keyword.name().equals(name);
    }

    record Keyword(String name) implements Value {
    }

    record Px(double amount) implements Value {
    }

    record Em(double amount) implements Value {
    }

    record Percentage(double amount) implements Value {
    }

    record Number(double amount) implements Value {
    }

    /** @param rgb the red, green and blue parts, as in {@code 0xRRGGBB} */
    record Color(int rgb) implements Value {
    }
}
