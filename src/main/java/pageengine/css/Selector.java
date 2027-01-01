package pageengine.css;

import java.util.List;

/** Compounds from the outermost element to the one that the selector is about. */
public final class Selector {

    /** More steps are not supported, so that the state of a match fits into one number. */
    static final int MAX_STEPS = Long.SIZE;

    /** Where an element must be, compared to the element of the step before. */
    enum Relation {
        DESCENDANT, CHILD, NEXT_SIBLING, LATER_SIBLING
    }

    record Step(Compound compound, Relation relation) {
    }

    private final List<Step> steps;
    private final PseudoElement pseudoElement;
    private final int specificity;

    Selector(List<Step> steps, PseudoElement pseudoElement) {
        this.steps = List.copyOf(steps);
        this.pseudoElement = pseudoElement;
        specificity = steps.stream().mapToInt(step -> step.compound().specificity())
                .reduce(pseudoElement == null ? 0 : 1, Compound::sum);
    }

    /** Null if the selector is about the element itself. */
    public PseudoElement pseudoElement() {
        return pseudoElement;
    }

    List<Step> steps() {
        return steps;
    }

    /** The compound of the element that the selector is about. */
    Compound target() {
        return steps.get(steps.size() - 1).compound();
    }

    /** A selector with a greater number wins over one with a smaller number. */
    public int specificity() {
        return specificity;
    }

    /** The name that an element must have, or null if it can have any. */
    public String elementName() {
        return target().elementName();
    }
}
