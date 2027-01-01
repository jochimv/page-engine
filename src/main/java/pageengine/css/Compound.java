package pageengine.css;

import java.util.Set;
import pageengine.html.Element;

/**
 * The part of a selector that describes one element, such as {@code p.note#first}.
 *
 * @param elementName null if the element can have any name
 */
record Compound(String elementName, Set<String> ids, Set<String> classes) {

    boolean matches(Element element) {
        return (elementName == null || elementName.equals(element.name()))
                && (ids.isEmpty() || (ids.size() == 1 && ids.contains(element.id())))
                && (classes.isEmpty() || element.classes().containsAll(classes));
    }
}
