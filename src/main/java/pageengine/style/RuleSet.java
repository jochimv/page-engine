package pageengine.style;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pageengine.css.Declaration;
import pageengine.css.PseudoElement;
import pageengine.css.Rule;
import pageengine.css.Selector;
import pageengine.css.SelectorMatcher;
import pageengine.html.Element;

/** Rules in their order, grouped by the name of the element that they are for. */
final class RuleSet {

    private record Entry(Selector selector, SelectorMatcher matcher, int order, List<Declaration> declarations) {
    }

    private static final Comparator<Entry> WEAKEST_FIRST =
            Comparator.comparingInt((Entry entry) -> entry.selector().specificity()).thenComparingInt(Entry::order);

    /** @param elementName null for selectors without an element name */
    private record Key(PseudoElement pseudoElement, String elementName) {
    }

    private final Map<Key, List<Entry>> entries = new HashMap<>();
    private int count;

    void add(List<Rule> rules) {
        for (Rule rule : rules) {
            for (Selector selector : rule.selectors()) {
                entries.computeIfAbsent(new Key(selector.pseudoElement(), selector.elementName()), key -> new ArrayList<>())
                        .add(new Entry(selector, new SelectorMatcher(selector), count, rule.declarations()));
            }
            count++;
        }
    }

    /**
     * The declarations of all rules for the element, the strongest last.
     *
     * @param pseudoElement null for the element itself
     */
    List<Declaration> declarationsFor(Element element, PseudoElement pseudoElement) {
        List<Entry> matching = new ArrayList<>();
        for (String name : new String[] {null, element.name()}) {
            for (Entry entry : entries.getOrDefault(new Key(pseudoElement, name), List.of())) {
                if (entry.matcher().matches(element)) {
                    matching.add(entry);
                }
            }
        }
        matching.sort(WEAKEST_FIRST);
        List<Declaration> declarations = new ArrayList<>();
        matching.forEach(entry -> declarations.addAll(entry.declarations()));
        return declarations;
    }
}
