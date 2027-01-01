package pageengine.css;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Finds the ends of things in lists of tokens. */
final class TokenLists {

    private TokenLists() {
    }

    /** The position after the token at the start or, if it opens a bracket, after the closing bracket. */
    static int endOfComponent(List<CssToken> tokens, int start) {
        Deque<String> closingBrackets = new ArrayDeque<>();
        int position = start;
        do {
            CssToken token = tokens.get(position++);
            String closing = token.closingBracket();
            if (closing != null) {
                closingBrackets.push(closing);
            } else if (!closingBrackets.isEmpty() && token.isSign(closingBrackets.peek())) {
                closingBrackets.pop();
            }
        } while (!closingBrackets.isEmpty() && position < tokens.size());
        return position;
    }
}
