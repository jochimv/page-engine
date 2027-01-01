package pageengine.layout;

import java.util.List;

/** Text and inline elements that are laid out in lines. */
public final class Paragraph implements Content {

    private final List<InlineItem> items;
    private List<Line> lines = List.of();

    Paragraph(List<InlineItem> items) {
        this.items = List.copyOf(items);
    }

    List<InlineItem> items() {
        return items;
    }

    void setLines(List<Line> newLines) {
        lines = List.copyOf(newLines);
    }

    public List<Line> lines() {
        return lines;
    }
}
