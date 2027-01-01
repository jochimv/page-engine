package pageengine.layout;

import java.util.ArrayList;
import java.util.List;

/** The pieces between two places where the line may end. */
final class Segment {

    private final List<Piece> pieces = new ArrayList<>();
    private boolean endsLine;

    void add(Piece piece) {
        pieces.add(piece);
    }

    List<Piece> pieces() {
        return pieces;
    }

    /** Takes away the inline elements that have started at the end of this segment, but have no content in it. */
    List<Piece> removeStartsAtEnd() {
        int keep = pieces.size();
        while (keep > 0 && pieces.get(keep - 1) instanceof Piece.Start) {
            keep--;
        }
        List<Piece> end = pieces.subList(keep, pieces.size());
        List<Piece> starts = List.copyOf(end);
        end.clear();
        return starts;
    }

    void endLine() {
        endsLine = true;
    }

    /** Whether the page asks for a new line after this segment. */
    boolean endsLine() {
        return endsLine;
    }

    /** Whether it makes a line of its own visible. Elements without text, edges or margins do not. */
    boolean isVisible() {
        return endsLine || pieces.stream().anyMatch(piece -> piece instanceof Piece.Text || piece.width() != 0);
    }

    double width() {
        return pieces.stream().mapToDouble(Piece::width).sum();
    }

    /** The width without the space at the end, which does not need room in the line. */
    double widthWithoutSpace() {
        for (int i = pieces.size() - 1; i >= 0; i--) {
            if (pieces.get(i) instanceof Piece.Text text) {
                return text.endsWithSpace() ? width() - text.width() + text.withoutLastCharacter().width() : width();
            }
        }
        return width();
    }
}
