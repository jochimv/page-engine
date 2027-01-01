package pageengine.layout;

/** What a block can contain: other blocks, and paragraphs of text and inline elements between them. */
public sealed interface Content permits BlockBox, Paragraph {

    /** Moves everything inside too. */
    void moveBy(double dx, double dy);
}
