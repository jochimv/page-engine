package pageengine.css;

import java.util.ArrayList;
import java.util.List;
import pageengine.html.Element;

/**
 * Finds the elements that a selector is about. For an element, its ancestors and the siblings before them, it remembers which
 * steps of the selector can end there. This makes it fast for elements in the order of the page. Trying the combinations one
 * by one could take forever for long selectors in large pages.
 */
public final class SelectorMatcher {

    /**
     * Every bit stands for one step of the selector.
     *
     * @param here the steps that can end at the element
     * @param above those that can end at any of its ancestors
     * @param before those that can end at any sibling before it
     */
    private record State(Element element, long here, long above, long before) {
    }

    private final Selector selector;
    /** The states of the last element and its ancestors, from the root inwards. */
    private final List<State> path = new ArrayList<>();

    public SelectorMatcher(Selector selector) {
        this.selector = selector;
    }

    public boolean matches(Element element) {
        if (!selector.target().matches(element)) {
            return false;
        }
        int last = selector.steps().size() - 1;
        return last == 0 || (stateOf(element).here >> last & 1) == 1;
    }

    private State stateOf(Element element) {
        Element parent = element.parent();
        State above = parent == null ? null : stateOf(parent);
        State state = element.depth() < path.size() ? path.get(element.depth()) : null;
        if (state != null && state.element == element) {
            return state;
        }
        if (parent == null) {
            state = next(element, null, null);
        } else {
            boolean canContinue = state != null && state.element.parent() == parent
                    && state.element.position() < element.position();
            int position = canContinue ? state.element.position() : 0;
            state = canContinue ? state : null;
            for (Element sibling : parent.childElements().subList(position, element.position())) {
                state = next(sibling, above, state);
            }
        }
        if (element.depth() < path.size()) {
            path.set(element.depth(), state);
        } else {
            path.add(state);
        }
        return state;
    }

    /** @param previous the state of the sibling directly before the element, or null */
    private State next(Element element, State parent, State previous) {
        long parentHere = parent == null ? 0 : parent.here;
        long above = parent == null ? 0 : parent.above | parent.here;
        long previousHere = previous == null ? 0 : previous.here;
        long before = previous == null ? 0 : previous.before | previous.here;
        long here = 0;
        for (int i = 0; i < selector.steps().size(); i++) {
            Selector.Step step = selector.steps().get(i);
            long stepsBefore = switch (step.relation()) {
                case DESCENDANT -> above;
                case CHILD -> parentHere;
                case NEXT_SIBLING -> previousHere;
                case LATER_SIBLING -> before;
            };
            if ((i == 0 || (stepsBefore >> i - 1 & 1) == 1) && step.compound().matches(element)) {
                here |= 1L << i;
            }
        }
        return new State(element, here, above, before);
    }
}
