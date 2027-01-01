package pageengine.layout;

import pageengine.html.Element;
import pageengine.style.Style;

/** A piece of a paragraph before it is broken into lines. */
sealed interface InlineItem {

    /** @param text the text with runs of white space already replaced by single spaces */
    record Text(String text, Style style) implements InlineItem {
    }

    /** @param first false if the element was interrupted by a block and goes on here */
    record Start(Element element, Style style, boolean first) implements InlineItem {
    }

    /** @param last false if the element is interrupted by a block and goes on after it */
    record End(Style style, boolean last) implements InlineItem {
    }

    record LineBreak() implements InlineItem {
    }

    /** A block that stands in the line like a letter. */
    record Box(BlockBox box) implements InlineItem {
    }

    /** The sign in front of a list item, if it is part of the first line. */
    record Symbol(Style style) implements InlineItem {
    }
}
