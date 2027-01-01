package pageengine.layout;

import java.util.ArrayList;
import java.util.List;

/** The pieces between two places where the line may end. */
final class Segment {

    private final List<Piece> pieces = new ArrayList<>();
    private boolean endsLine;
    private int sizeAtLineBreak;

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
        for (Piece piece : endsLine ? pieces.subList(0, sizeAtLineBreak) : pieces) {
            if (piece instanceof Piece.Text text && text.endsWithSpace()) {
                return width + text.withoutLastCharacter().width();
            }
            width += piece.width();
        }
        return width;
    }
}
