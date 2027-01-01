package pageengine.layout;

import java.util.ArrayList;
import java.util.List;
import pageengine.css.PseudoElement;
import pageengine.html.Element;
import pageengine.html.Node;
import pageengine.html.PageFiles;
import pageengine.html.Text;
import pageengine.image.Picture;
import pageengine.image.Pictures;
import pageengine.style.ListStyle;
import pageengine.style.Style;
import pageengine.style.StyleResolver;
import pageengine.style.TextStyle;
import pageengine.style.Viewport;

/**
 * Turns elements into boxes. Inline content goes into paragraphs. A block inside an inline element splits that element into
 * a part before and a part after the block.
 */
final class BoxTreeBuilder {

    /** Marks where a word can be divided, which the engine never does. */
    private static final char SOFT_HYPHEN = '\u00AD';

    private final StyleResolver styles;
    private final ListCounter listCounter = new ListCounter();

    private final Pictures pictures;

    private BoxTreeBuilder(StyleResolver styles, Pictures pictures) {
        this.styles = styles;
        this.pictures = pictures;
    }

    /** Returns null if the page is not displayed at all. */
    static BlockBox build(Element html, PageFiles files, Viewport viewport) {
        StyleResolver styles = new StyleResolver(html, files, viewport);
        Style style = styles.resolve(html, null);
        if (style.display() == Style.Display.NONE) {
            return null;
        }
        return new BoxTreeBuilder(styles, styles.pictures()).buildBlock(html, style);
    }

    private BlockBox buildBlock(Element element, Style style) {
        Marker marker = null;
        if (style.display() == Style.Display.LIST_ITEM) {
            int number = listCounter.nextNumber(element);
            marker = style.listStyle().type() == ListStyle.Type.NONE ? null : new Marker(style, number);
        }
        boolean inside = marker != null && style.listStyle().inside();
        BlockBox block = new BlockBox(element, style, inside ? null : marker);
        ContentBuilder content = new ContentBuilder(block);
        if (inside) {
            content.items.add(marker.asItem());
        }
        content.addChildren(element, style);
        content.finishParagraph(marker != null && block.contents().isEmpty());
        return block;
    }

    /** Collects the content of one block. */
    private final class ContentBuilder {

        private final BlockBox block;
        private final List<InlineItem.Start> openElements = new ArrayList<>();
        private List<InlineItem> items = new ArrayList<>();
        /** Whether a space would not show, because it comes after another one or at the start of a line. */
        private boolean afterSpace = true;
        private final TextTransformer transformer = new TextTransformer();

        ContentBuilder(BlockBox block) {
            this.block = block;
        }

        void addChildren(Element parent, Style parentStyle) {
            addGenerated(parent, PseudoElement.BEFORE, parentStyle);
            boolean isList = ListCounter.isList(parent);
            if (isList) {
                listCounter.startList(parent);
            }
            for (Node child : parent.children()) {
                switch (child) {
                    case Text text -> addText(text.content(), parentStyle);
                    case Element element -> addElement(element, styles.resolve(element, parentStyle));
                }
            }
            if (isList) {
                listCounter.endList();
            }
            addGenerated(parent, PseudoElement.AFTER, parentStyle);
        }

        /** Adds the text from a style sheet, as if it was in an element of its own. */
        private void addGenerated(Element parent, PseudoElement position, Style parentStyle) {
            Style style = parent.isGenerated() ? null : styles.resolve(parent, position, parentStyle);
            if (style != null) {
                addElement(Element.generated(position.cssName(), style.content()), style);
            }
        }

        private void addElement(Element element, Style style) {
            if (element.name().equals("img") && !element.isGenerated()) {
                addPicture(element, style);
                return;
            }
            switch (style.display()) {
                case NONE -> {
                }
                case BLOCK, LIST_ITEM -> addBlock(buildBlock(element, style));
                case INLINE_BLOCK -> addBoxInLine(buildBlock(element, style));
                case INLINE -> {
                    if (element.name().equals("br")) {
                        addLineBreak();
                    } else {
                        addInline(element, style);
                    }
                }
            }
        }

        /** Adds a picture or, if there is none, the text that describes it. */
        private void addPicture(Element element, Style style) {
            String address = element.attribute("src");
            Picture picture = address == null ? null : pictures.find(address);
            String description = element.attribute("alt");
            if (picture == null) {
                if (description != null && !description.isBlank()) {
                    addElement(Element.generated("img", description), style);
                }
                return;
            }
            BlockBox box = new BlockBox(element, style, picture);
            switch (style.display()) {
                case NONE -> {
                }
                case BLOCK, LIST_ITEM -> addBlock(box);
                case INLINE, INLINE_BLOCK -> addBoxInLine(box);
            }
        }

        private void addBoxInLine(BlockBox box) {
            items.add(new InlineItem.Box(box));
            afterSpace = false;
            transformer.startNewWord();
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
            finishParagraph(false);
            openElements.forEach(element -> child.moveWith(element.style().offset()));
            block.add(child);
            for (InlineItem.Start start : openElements) {
                items.add(new InlineItem.Start(start.element(), start.style(), false));
            }
        }

        private void addLineBreak() {
            removeSpaceAtEnd();
            items.add(new InlineItem.LineBreak());
            afterSpace = true;
            transformer.startNewWord();
        }

        private void addText(String text, Style style) {
            TextStyle.WhiteSpace whiteSpace = style.text().whiteSpace();
            StringBuilder shown = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '\n' && whiteSpace.keepsLineBreaks()) {
                    finishText(shown, style);
                    addLineBreak();
                } else if (c != ' ' && c != '\n' && c != '\t' || whiteSpace.keepsSpaces()) {
                    if (c != SOFT_HYPHEN) {
                        shown.append(c);
                        afterSpace = false;
                    }
                } else if (!afterSpace) {
                    shown.append(' ');
                    afterSpace = true;
                }
            }
            finishText(shown, style);
        }

        private void finishText(StringBuilder text, Style style) {
            if (!text.isEmpty()) {
                items.add(new InlineItem.Text(transformer.transform(text.toString(), style.text().transform()), style));
                text.setLength(0);
            }
        }

        /** Removes a space at the end of a line, where it does not show. */
        private void removeSpaceAtEnd() {
            int last = items.size() - 1;
            while (last >= 0 && items.get(last) instanceof InlineItem.End) {
                last--;
            }
            if (last >= 0 && items.get(last) instanceof InlineItem.Text text && text.text().endsWith(" ")
                    && !text.style().text().whiteSpace().keepsSpaces()) {
                String shorter = text.text().substring(0, text.text().length() - 1);
                if (shorter.isEmpty()) {
                    items.remove(last);
                } else {
                    items.set(last, new InlineItem.Text(shorter, text.style()));
                }
            }
        }

        /** @param alwaysVisible whether there is a line even if nothing can be seen in it */
        void finishParagraph(boolean alwaysVisible) {
            removeSpaceAtEnd();
            if (!items.isEmpty() || alwaysVisible) {
                block.add(new Paragraph(items, alwaysVisible));
            }
            items = new ArrayList<>();
            afterSpace = true;
            transformer.startNewWord();
        }
    }
}
