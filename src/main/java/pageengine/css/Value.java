package pageengine.css;

import java.util.Map;

/** The value of a property as it was written. */
public sealed interface Value {

    default boolean isKeyword(String name) {
        return this instanceof Keyword keyword && keyword.name().equals(name);
    }

    record Keyword(String name) implements Value {
    }

    record Length(double amount, Unit unit) implements Value {
    }

    /**
     * The result of a calculation.
     *
     * @param lengths how much there is of every unit
     */
    record Sum(Map<Unit, Double> lengths, double percentage) implements Value {
    }

    record Text(String text) implements Value {
    }

    record Percentage(double amount) implements Value {
    }

    record Number(double amount) implements Value {
    }

    /** @param rgb the transparency, which is 0 for most colors, and the red, green and blue parts, as in {@code 0xTTRRGGBB} */
    record Color(int rgb) implements Value {
    }
}
