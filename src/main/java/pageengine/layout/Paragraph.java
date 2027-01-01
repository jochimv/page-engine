package pageengine.layout;

import java.util.List;

/** Text and inline elements that are laid out in lines. */
public final class Paragraph implements Content {

    private final List<InlineItem> items;
    private final boolean alwaysVisible;
    private List<Line> lines = List.of();

    /** @param alwaysVisible whether there is a line even without anything in it */
    Paragraph(List<InlineItem> items, boolean alwaysVisible) {
        this.items = List.copyOf(items);
        this.alwaysVisible = alwaysVisible;
    }

    boolean isAlwaysVisible() {
        return alwaysVisible;
    }

    List<InlineItem> items() {
        return items;
    }

    void setLines(List<Line> newLines) {
        lines = List.copyOf(newLines);
    }

    @Override
    public void moveBy(double dx, double dy) {
        lines = lines.stream().map(line -> line.movedBy(dx, dy)).toList();
    }

    public List<Line> lines() {
        return lines;
    }
}
