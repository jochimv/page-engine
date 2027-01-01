package pageengine.css;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import pageengine.html.Element;

/** A condition in a selector, apart from names, ids and classes. */
sealed interface Condition {

    boolean matches(Element element);

    record Link() implements Condition {

        @Override
        public boolean matches(Element element) {
            return element.name().matches("a|area") && element.attribute("href") != null;
        }
    }

    /** @param operator what is in front of the "=", or null if the attribute only has to be there */
    record Attribute(String name, String operator, String value, boolean ignoreCase) implements Condition {

        @Override
        public boolean matches(Element element) {
            String actual = element.attribute(name);
            if (actual == null || operator == null) {
                return actual != null;
            }
            String wanted = value;
            if (ignoreCase) {
                actual = actual.toLowerCase(Locale.ROOT);
                wanted = wanted.toLowerCase(Locale.ROOT);
            }
            return switch (operator) {
                case "" -> actual.equals(wanted);
                case "~" -> Arrays.asList(actual.split("[ \t\n\f\r]+")).contains(wanted) && !wanted.isEmpty();
                case "|" -> actual.equals(wanted) || actual.startsWith(wanted + "-");
                case "^" -> !wanted.isEmpty() && actual.startsWith(wanted);
                case "$" -> !wanted.isEmpty() && actual.endsWith(wanted);
                case "*" -> !wanted.isEmpty() && actual.contains(wanted);
                default -> throw new IllegalStateException("Unknown operator " + operator);
            };
        }
    }

    /** The position among the elements with the same parent is {@code step * n + offset} for some n that is not negative. */
    record NthChild(int step, int offset) implements Condition {

        @Override
        public boolean matches(Element element) {
            int distance = element.position() - offset;
            return step == 0 ? distance == 0 : distance % step == 0 && distance / step >= 0;
        }
    }

    record LastChild() implements Condition {

        @Override
        public boolean matches(Element element) {
            return element.parent() == null || element.position() == element.parent().childElements().size();
        }
    }

    record Root() implements Condition {

        @Override
        public boolean matches(Element element) {
            return element.parent() == null;
        }
    }

    record Not(List<Compound> compounds) implements Condition {

        @Override
        public boolean matches(Element element) {
            return compounds.stream().noneMatch(compound -> compound.matches(element));
        }
    }
}
