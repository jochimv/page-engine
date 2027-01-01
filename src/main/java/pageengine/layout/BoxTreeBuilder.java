package pageengine.layout;

import java.util.ArrayList;
import java.util.List;
import pageengine.html.Element;
import pageengine.html.Node;
import pageengine.html.Text;
import pageengine.style.Style;
import pageengine.style.StyleResolver;
import pageengine.style.Viewport;

/**
 * Turns elements into boxes. Inline content goes into paragraphs. A block inside an inline element splits that element into
 * a part before and a part after the block.
 */
final class BoxTreeBuilder {

    /** Marks where a word can be divided, which the engine never does. */
    private static final char SOFT_HYPHEN = '\u00AD';

    private final StyleResolver styles;

    private BoxTreeBuilder(StyleResolver styles) {
        this.styles = styles;
    }

    /** Returns null if the page is not displayed at all. */
    static BlockBox build(Element html, Viewport viewport) {
        StyleResolver styles = new StyleResolver(html, viewport);
        Style style = styles.resolve(html, null);
        if (style.display() == Style.Display.NONE) {
            return null;
        }
        return new BoxTreeBuilder(styles).buildBlock(html, style);
    }

    private BlockBox buildBlock(Element element, Style style) {
        BlockBox block = new BlockBox(element, style);
        ContentBuilder content = new ContentBuilder(block);
        content.addChildren(element, style);
        content.finishParagraph();
        return block;
    }

    /** Collects the content of one block. */
    private final class ContentBuilder {

        private final BlockBox block;
        private final List<InlineItem.Start> openElements = new ArrayList<>();
        private List<InlineItem> items = new ArrayList<>();
        /** True at the start of a line too, because white space does not show there. */
        private boolean afterSpace = true;

        ContentBuilder(BlockBox block) {
            this.block = block;
        }

        void addChildren(Element parent, Style parentStyle) {
            for (Node child : parent.children()) {
                switch (child) {
                    case Text text -> addText(text.content(), parentStyle);
                    case Element element -> addElement(element, styles.resolve(element, parentStyle));
                }
            }
        }

        private void addElement(Element element, Style style) {
            switch (style.display()) {
                case NONE -> {
                }
                case BLOCK -> addBlock(buildBlock(element, style));
                case INLINE -> {
                    if (element.name().equals("br")) {
                        removeSpaceAtEnd();
                        items.add(new InlineItem.LineBreak());
                        afterSpace = true;
                    } else {
                        addInline(element, style);
                    }
                }
            }
        }

        private void addInline(Element element, Style style) {
            InlineItem.Start start = new InlineItem.Start(element, style, true);
            items.add(start);
            openElements.add(start);
            addChildren(element, style);
            openElements.remove(openElements.size() - 1);
            items.add(new InlineItem.End(style, true));
        }

        private void addBlock(BlockBox child) {
            for (int i = openElements.size() - 1; i >= 0; i--) {
                items.add(new InlineItem.End(openElements.get(i).style(), false));
            }
            finishParagraph();
            block.add(child);
            for (InlineItem.Start start : openElements) {
                items.add(new InlineItem.Start(start.element(), start.style(), false));
            }
        }

        private void addText(String text, Style style) {
            StringBuilder collapsed = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == SOFT_HYPHEN) {
                    continue;
                }
                boolean space = c == ' ' || c == '\n' || c == '\t';
                if (!space) {
                    collapsed.append(c);
                } else if (!afterSpace) {
                    collapsed.append(' ');
                }
                afterSpace = space;
            }
            if (!collapsed.isEmpty()) {
                items.add(new InlineItem.Text(collapsed.toString(), style));
            }
        }

        /** Removes a space at the end of a line, where it does not show. */
        private void removeSpaceAtEnd() {
            int last = items.size() - 1;
            while (last >= 0 && items.get(last) instanceof InlineItem.End) {
                last--;
            }
            if (last >= 0 && items.get(last) instanceof InlineItem.Text text && text.text().endsWith(" ")) {
                String shorter = text.text().substring(0, text.text().length() - 1);
                if (shorter.isEmpty()) {
                    items.remove(last);
                } else {
                    items.set(last, new InlineItem.Text(shorter, text.style()));
                }
            }
        }

        void finishParagraph() {
            removeSpaceAtEnd();
            if (!items.isEmpty()) {
                block.add(new Paragraph(items));
            }
            items = new ArrayList<>();
            afterSpace = true;
        }
    }
}
