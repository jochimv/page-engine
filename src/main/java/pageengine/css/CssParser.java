package pageengine.css;

import java.util.ArrayList;
import java.util.List;
import pageengine.css.CssToken.Type;

/** Reads style sheets and {@code style} attributes. What it does not know or understand is skipped. */
public final class CssParser {

    private CssParser() {
    }

    public static List<Rule> parseStyleSheet(String source) {
        List<CssToken> tokens = CssTokenizer.tokenize(source);
        List<Rule> rules = new ArrayList<>();
        int position = 0;
        while (position < tokens.size()) {
            CssToken token = tokens.get(position);
            if (token.is(Type.SPACE) || token.isSign("<!--") || token.isSign("-->")) {
                position++;
            } else if (token.is(Type.AT_KEYWORD)) {
                position = endOfStatement(tokens, position);
            } else {
                int block = position;
                while (block < tokens.size() && !tokens.get(block).isSign("{")) {
                    block = TokenLists.endOfComponent(tokens, block);
                }
                if (block == tokens.size()) {
                    break;
                }
                int end = TokenLists.endOfComponent(tokens, block);
                List<Selector> selectors = SelectorParser.parse(tokens.subList(position, block));
                if (!selectors.isEmpty()) {
                    boolean closed = tokens.get(end - 1).isSign("}");
                    rules.add(new Rule(selectors,
                            parseDeclarations(tokens.subList(block + 1, closed ? end - 1 : end))));
                }
                position = end;
            }
        }
        return rules;
    }

    public static List<Declaration> parseStyleAttribute(String source) {
        return parseDeclarations(CssTokenizer.tokenize(source));
    }

    private static List<Declaration> parseDeclarations(List<CssToken> tokens) {
        List<Declaration> declarations = new ArrayList<>();
        int position = 0;
        while (position < tokens.size()) {
            CssToken token = tokens.get(position);
            if (token.is(Type.SPACE) || token.isSign(";")) {
                position++;
                continue;
            }
            int end = endOfStatement(tokens, position);
            int colon = position + 1;
            if (colon < end && tokens.get(colon).is(Type.SPACE)) {
                colon++;
            }
            if (token.is(Type.IDENT) && colon < end && tokens.get(colon).isSign(":")) {
                int valueEnd = tokens.get(end - 1).isSign(";") ? end - 1 : end;
                declarations.addAll(DeclarationParser.parse(token.text(), tokens.subList(colon + 1, valueEnd)));
            }
            position = end;
        }
        return declarations;
    }

    /** The position after the next semicolon or block in braces, whichever comes first. */
    private static int endOfStatement(List<CssToken> tokens, int start) {
        int position = start;
        while (position < tokens.size()) {
            CssToken token = tokens.get(position);
            position = TokenLists.endOfComponent(tokens, position);
            if (token.isSign(";") || token.isSign("{")) {
                break;
            }
        }
        return position;
    }
}
