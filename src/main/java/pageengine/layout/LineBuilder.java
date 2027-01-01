package pageengine.layout;

import java.util.ArrayList;
import java.util.List;
import pageengine.font.TextFont;
import pageengine.style.LineHeight;
import pageengine.style.Style;

/** Places the pieces of one line next to each other and on a common baseline. */
final class LineBuilder {

    private static final char NO_BREAK_SPACE = '\u00A0';

    private final Style blockStyle;
    private final double availableWidth;
    private final List<InlineItem.Start> openElements;
    private final List<Piece> pieces;
    private final List<Fragment> fragments = new ArrayList<>();
    /** The fragments of the open elements: where they are in the list, and where they start. */
    private final List<OpenFragment> openFragments = new ArrayList<>();
    private double x;
    private double baseline;
    private double extraPerSpace;
    /** The width of kept spaces at the end, which do not count when the line is aligned. */
    private double hangingWidth;

    private record OpenFragment(int index, double x, boolean start) {
    }

    /**
     * @param availableWidth the width that percentages refer to
     * @param openElements the elements that are open at the start of the line; updated to those open at its end
     */
    LineBuilder(Style blockStyle, double availableWidth, List<InlineItem.Start> openElements, List<Segment> segments) {
        this.blockStyle = blockStyle;
        this.availableWidth = availableWidth;
        this.openElements = openElements;
        pieces = joinTexts(segments);
        removeSpaceAtEnd();
    }

    private static List<Piece> joinTexts(List<Segment> segments) {
        List<Piece> joined = new ArrayList<>();
        for (Segment segment : segments) {
            for (Piece piece : segment.pieces()) {
                int last = joined.size() - 1;
                if (last >= 0 && joined.get(last) instanceof Piece.Text before && piece instanceof Piece.Text text
                        && before.isContinuedBy(text)) {
                    joined.set(last, before.joinedWith(text));
                } else {
                    joined.add(piece);
                }
            }
        }
        return joined;
    }

    private void removeSpaceAtEnd() {
        for (int i = pieces.size() - 1; i >= 0; i--) {
            if (pieces.get(i) instanceof Piece.Text text) {
                if (text.keepsSpaces()) {
                    hangingWidth = text.width() - text.withoutSpaceAtEnd().width();
                } else {
                    pieces.set(i, text.withoutSpaceAtEnd());
                }
                return;
            }
        }
    }

    /**
     * @param lineWidth the width in which the line is aligned
     * @param last whether this is a last line, which is not justified
     */
    Line build(double left, double top, double lineWidth, boolean last) {
        double width = pieces.stream().mapToDouble(Piece::width).sum() - hangingWidth;
        double free = Math.max(0, lineWidth - width);
        double indent = switch (blockStyle.text().align()) {
            case LEFT -> 0;
            case RIGHT -> free;
            case CENTER -> free / 2;
            case JUSTIFY -> {
                long spaces = pieces.stream().mapToLong(LineBuilder::countSpaces).sum();
                extraPerSpace = last || spaces == 0 ? 0 : free / spaces;
                width += extraPerSpace * spaces;
                yield 0;
            }
        };
        double height = placeBaseline(top);
        x = left + indent;
        openElements.forEach(element -> openFragment(false));
        pieces.forEach(this::place);
        while (!openFragments.isEmpty()) {
            closeFragment(openElements.get(openFragments.size() - 1), false);
        }
        return new Line(left + indent, top, width, height, List.copyOf(fragments));
    }

    private static long countSpaces(Piece piece) {
        return piece instanceof Piece.Text text ? countSpaces(text.item().text().substring(text.from(), text.to())) : 0;
    }

    private static long countSpaces(String text) {
        return text.chars().filter(c -> c == ' ' || c == NO_BREAK_SPACE).count();
    }

    /** Makes the line high enough for the block and all its inline elements, and returns its height. */
    private double placeBaseline(double top) {
        List<Style> styles = new ArrayList<>(List.of(blockStyle));
        openElements.forEach(element -> styles.add(element.style()));
        for (Piece piece : pieces) {
            if (piece instanceof Piece.Start start) {
                styles.add(start.item().style());
            }
        }
        double above = Double.NEGATIVE_INFINITY;
        double below = Double.NEGATIVE_INFINITY;
        for (Style style : styles) {
            TextFont font = style.font();
            int ascent = font.ascent();
            int descent = font.descent();
            double lineHeight = switch (style.lineHeight()) {
                case LineHeight.Normal normal -> font.lineHeight();
                case LineHeight.Factor factor -> factor.factor() * style.fontSize();
                case LineHeight.Px px -> px.amount();
            };
            double styleAbove = ascent + Math.floor((lineHeight - ascent - descent) / 2);
            above = Math.max(above, styleAbove);
            below = Math.max(below, lineHeight - styleAbove);
        }
        baseline = top + above;
        return above + below;
    }

    private void place(Piece piece) {
        switch (piece) {
            case Piece.Start start -> {
                double margin = start.item().first() ? start.item().style().margin().left().toPx(availableWidth) : 0;
                x += margin;
                openElements.add(start.item());
                openFragment(start.item().first());
                x += start.width() - margin;
            }
            case Piece.End end -> {
                double margin = end.item().last() ? end.item().style().margin().right().toPx(availableWidth) : 0;
                x += end.width() - margin;
                closeFragment(openElements.remove(openElements.size() - 1), end.item().last());
                x += margin;
            }
            case Piece.Tab tab -> x += tab.width();
            case Piece.Text text -> {
                String characters = text.item().text().substring(text.from(), text.to());
                double width = text.width() + extraPerSpace * countSpaces(characters);
                if (!characters.isEmpty()) {
                    fragments.add(new Fragment.Text(characters, text.item().style(), x, baseline, width, extraPerSpace));
                }
                x += width;
            }
        }
    }

    private void openFragment(boolean start) {
        openFragments.add(new OpenFragment(fragments.size(), x, start));
        fragments.add(null);
    }

    private void closeFragment(InlineItem.Start item, boolean end) {
        OpenFragment open = openFragments.remove(openFragments.size() - 1);
        Style style = item.style();
        double above = style.font().ascent() + style.border().top().width()
                + style.padding().top().toPx(availableWidth);
        double below = style.font().descent() + style.border().bottom().width()
                + style.padding().bottom().toPx(availableWidth);
        fragments.set(open.index(), new Fragment.Inline(item.element(), style, open.x(), baseline - above,
                x - open.x(), above + below, open.start(), end));
    }
}
