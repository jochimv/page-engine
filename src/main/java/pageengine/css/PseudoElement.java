package pageengine.css;

import java.util.Locale;

/** Text that a style sheet adds to an element. */
public enum PseudoElement {
    BEFORE, AFTER;

    /** Returns null if the engine does not know it. */
    static PseudoElement named(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "before" -> BEFORE;
            case "after" -> AFTER;
            default -> null;
        };
    }

    public String cssName() {
        return "::" + name().toLowerCase(Locale.ROOT);
    }
}
