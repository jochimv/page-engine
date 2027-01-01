package pageengine.layout;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import pageengine.html.Element;

/** Counts the items of lists, which can be inside each other. */
final class ListCounter {

    private static final Set<String> LISTS = Set.of("ol", "ul", "menu", "dir");

    private final Deque<Integer> lastNumbers = new ArrayDeque<>(Set.of(0));

    static boolean isList(Element element) {
        return LISTS.contains(element.name());
    }

    void startList(Element list) {
        int start = list.name().equals("ol") ? number(list, "start", 1) : 1;
        lastNumbers.push(start - 1);
    }

    void endList() {
        lastNumbers.pop();
    }

    int nextNumber(Element item) {
        int next = lastNumbers.pop() + 1;
        int number = item.name().equals("li") ? number(item, "value", next) : next;
        lastNumbers.push(number);
        return number;
    }

    private static int number(Element element, String attribute, int otherwise) {
        String text = element.attribute(attribute);
        return text != null && text.strip().matches("[+-]?[0-9]{1,9}") ? Integer.parseInt(text.strip()) : otherwise;
    }
}
