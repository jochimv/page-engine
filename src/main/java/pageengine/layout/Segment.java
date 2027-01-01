package pageengine.layout;

import java.util.ArrayList;
import java.util.List;

/** The pieces between two places where the line may end. */
final class Segment {

    private final List<Piece> pieces;
    private boolean endsLine;
    private int sizeAtLineBreak;

    Segment() {
        this(List.of());
    }

    private Segment(List<Piece> pieces) {
        this.pieces = new ArrayList<>(pieces);
    }

    void add(Piece piece) {
        pieces.add(piece);
    }

    List<Piece> pieces() {
        return pieces;
    }

    /** Takes away the inline elements that have started at the end of this segment, but have no content in it. */
    List<Piece> removeStartsAtEnd() {
        List<Piece> starts = List.copyOf(startsAtEnd());
        startsAtEnd().clear();
        return starts;
    }

    double widthOfStartsAtEnd() {
        return startsAtEnd().stream().mapToDouble(Piece::width).sum();
    }

    private List<Piece> startsAtEnd() {
        int keep = pieces.size();
        while (keep > 0 && pieces.get(keep - 1) instanceof Piece.Start) {
            keep--;
        }
        return pieces.subList(keep, pieces.size());
    }

    void endLine() {
        endsLine = true;
        sizeAtLineBreak = pieces.size();
    }

    /** Whether the page asks for a new line after this segment. */
    boolean endsLine() {
        return endsLine;
    }

    boolean isVisible() {
        return endsLine || pieces.stream().anyMatch(Piece::isVisible);
    }

    double width() {
        return pieces.stream().mapToDouble(Piece::width).sum();
    }

    /** The width that must fit into the line: only up to a space at the end or to a line break. */
    double neededWidth() {
        double width = 0;
        double upToSpace = 0;
        for (Piece piece : endsLine ? pieces.subList(0, sizeAtLineBreak) : pieces) {
            width += piece.width();
            if (piece instanceof Piece.Text text) {
                double spaces = text.width() - text.withoutSpaceAtEnd().width();
                upToSpace = spaces > 0 ? width - spaces : Double.NaN;
            } else if (piece.isAtom()) {
                upToSpace = Double.NaN;
            }
        }
        return pieces.stream().anyMatch(Piece.Text.class::isInstance) && !Double.isNaN(upToSpace) ? upToSpace : width;
    }

    /** The width without a space that would not show at the end of a line. */
    double widthWithoutSpaceAtEnd() {
        double spaceAtEnd = 0;
        for (Piece piece : pieces) {
            if (piece instanceof Piece.Text text) {
                spaceAtEnd = text.keepsSpaces() ? 0 : text.width() - text.withoutSpaceAtEnd().width();
            } else if (piece.isAtom()) {
                spaceAtEnd = 0;
            }
        }
        return width() - spaceAtEnd;
    }

    /** Gives tabs their width, which depends on where they are in the line. */
    void placeTabs(double start) {
        double x = start;
        for (int i = 0; i < pieces.size(); i++) {
            if (pieces.get(i) instanceof Piece.Tab tab) {
                pieces.set(i, tab.placedAt(x));
            }
            x += pieces.get(i).width();
        }
    }

    /**
     * Breaks a word that is too long for a line.
     *
     * @return what fits into the line, with at least one character, and the rest, or an empty list if it cannot be broken
     */
    List<Segment> split(double availableWidth) {
        double free = availableWidth;
        boolean hasText = false;
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            if (piece instanceof Piece.Text text && text.canBreakAnywhere() && text.to() > text.from()) {
                int end = text.endOfWhatFits(free);
                if (end == text.from() && !hasText) {
                    end += Character.charCount(text.item().text().codePointAt(end));
                }
                if (end < text.withoutSpaceAtEnd().to()) {
                    return splitAt(i, text, end);
                }
            }
            hasText |= piece instanceof Piece.Text;
            free -= piece.width();
        }
        return List.of();
    }

    private List<Segment> splitAt(int index, Piece.Text text, int end) {
        Segment first = new Segment(pieces.subList(0, index));
        List<Piece> starts = List.of();
        if (end > text.from()) {
            first.add(text.part(text.from(), end));
        } else {
            starts = first.removeStartsAtEnd();
        }
        Segment rest = new Segment(starts);
        rest.add(text.part(end, text.to()));
        pieces.subList(index + 1, pieces.size()).forEach(rest::add);
        rest.endsLine = endsLine;
        rest.sizeAtLineBreak = sizeAtLineBreak - index + starts.size();
        return List.of(first, rest);
    }
}
