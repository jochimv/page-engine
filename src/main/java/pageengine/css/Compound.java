package pageengine.css;

import java.util.List;
import java.util.Set;
import pageengine.html.Element;

/**
 * The part of a selector that describes one element, such as {@code p.note#first}.
 *
 * @param elementName null if the element can have any name
 */
record Compound(String elementName, Set<String> ids, Set<String> classes, List<Condition> conditions) {

    private static final int MAX_COUNT = 1023;

    boolean matches(Element element) {
        return (elementName == null || elementName.equals(element.name()))
                && (ids.isEmpty() || (ids.size() == 1 && ids.contains(element.id())))
                && (classes.isEmpty() || element.classes().containsAll(classes))
                && conditions.stream().allMatch(condition -> condition.matches(element));
    }

    /** Ids count more than any number of classes and conditions, and these more than any number of names. */
    int specificity() {
        int specificity = packed(ids.size(), classes.size(), elementName == null ? 0 : 1);
        for (Condition condition : conditions) {
            specificity = sum(specificity, condition instanceof Condition.Not(List<Compound> compounds)
                    ? compounds.stream().mapToInt(Compound::specificity).max().orElse(0) : packed(0, 1, 0));
        }
        return specificity;
    }

    static int sum(int a, int b) {
        return packed((a >> 20) + (b >> 20), (a >> 10 & MAX_COUNT) + (b >> 10 & MAX_COUNT),
                (a & MAX_COUNT) + (b & MAX_COUNT));
    }

    private static int packed(int ids, int classes, int names) {
        return Math.min(ids, MAX_COUNT) << 20 | Math.min(classes, MAX_COUNT) << 10 | Math.min(names, MAX_COUNT);
    }
}
