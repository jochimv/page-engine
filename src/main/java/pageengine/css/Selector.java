package pageengine.css;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import pageengine.html.Element;

/** Compounds from the outermost element to the one that the selector is about. */
public final class Selector {

    private static final int MAX_COUNT = 1023;

    /** @param child whether the element must be a child of the one before, and not just any descendant */
    record Step(Compound compound, boolean child) {
    }

    private final List<Step> steps;
    private final int specificity;

    Selector(List<Step> steps) {
        this.steps = List.copyOf(steps);
        int ids = 0;
        int classes = 0;
        int names = 0;
        for (Step step : steps) {
            ids += step.compound().ids().size();
            classes += step.compound().classes().size();
            names += step.compound().elementName() == null ? 0 : 1;
        }
        specificity = Math.min(ids, MAX_COUNT) << 20 | Math.min(classes, MAX_COUNT) << 10 | Math.min(names, MAX_COUNT);
    }

    /** A selector with a greater number wins over one with a smaller number. */
    public int specificity() {
        return specificity;
    }

    /** The name that an element must have, or null if it can have any. */
    public String elementName() {
        return steps.get(steps.size() - 1).compound().elementName();
    }

    public boolean matches(Element element) {
        int last = steps.size() - 1;
        if (!steps.get(last).compound().matches(element)) {
            return false;
        }
        return last == 0 || matchesAncestors(element);
    }

    /**
     * Follows the steps down from the root and keeps, for every element on the way, whether the steps so far can end there.
     * Trying the combinations one by one could take forever for long selectors in deep pages.
     */
    private boolean matchesAncestors(Element element) {
        List<Element> path = new ArrayList<>();
        for (Element e = element; e != null; e = e.parent()) {
            path.add(e);
        }
        Collections.reverse(path);
        boolean[] reached = new boolean[path.size()];
        for (int s = 0; s < steps.size(); s++) {
            Step step = steps.get(s);
            boolean[] next = new boolean[path.size()];
            boolean parentReached = false;
            boolean ancestorReached = false;
            for (int i = 0; i < next.length; i++) {
                boolean allowed = s == 0 || (step.child() ? parentReached : ancestorReached);
                next[i] = allowed && step.compound().matches(path.get(i));
                parentReached = reached[i];
                ancestorReached |= reached[i];
            }
            reached = next;
        }
        return reached[reached.length - 1];
    }
}
