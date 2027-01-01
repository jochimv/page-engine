package pageengine.css;

import java.util.List;

public sealed interface Declaration {

    boolean important();

    /** A single property with a value that is allowed for it. */
    record Known(Property property, Value value, boolean important) implements Declaration {
    }

    /** A custom property, whose name starts with two hyphens. */
    record Custom(String name, List<CssToken> value, boolean important) implements Declaration {
    }

    /** A declaration that can only be understood once its variables are replaced. */
    record WithVariables(String name, List<CssToken> value, boolean important) implements Declaration {
    }
}
