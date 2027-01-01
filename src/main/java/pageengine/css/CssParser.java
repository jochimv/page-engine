package pageengine.css;

import java.util.ArrayList;
import java.util.List;
import pageengine.css.CssToken.Type;
import pageengine.html.PageFiles;

/**
 * Reads the style sheets of one page, with the style sheets that they import, and {@code style} attributes. What it does not
 * know or understand is skipped.
 */
public final class CssParser {

    /** Limits for style sheets that import each other, or the same one again and again. */
    private static final int MAX_IMPORTS = 500;
    private static final int MAX_DEPTH = 30;

    private final PageFiles files;
    private final double windowWidth;
    private int imports;

    public CssParser(PageFiles files, double windowWidth) {
        this.files = files;
        this.windowWidth = windowWidth;
    }

    public List<Rule> parseStyleSheet(String source) {
        return parseRules(CssTokenizer.tokenize(source), "", 0);
    }

    /** Reads a style sheet in a file. A missing file counts as an empty one. */
    public List<Rule> parseStyleFile(String address) {
        return parseStyleFile(address, 0);
    }

    private List<Rule> parseStyleFile(String address, int depth) {
        String source = files.readText(address);
        String folder = address.substring(0, address.lastIndexOf('/') + 1);
        return source == null ? List.of() : parseRules(withFolder(CssTokenizer.tokenize(source), folder), folder, depth);
    }

    /** Addresses are written as seen from the style sheet. This changes those in {@code url()} to be seen from the page. */
    private static List<CssToken> withFolder(List<CssToken> tokens, String folder) {
        List<CssToken> result = new ArrayList<>(tokens);
        for (int i = 0; i < tokens.size(); i++) {
            CssToken token = tokens.get(i);
            if (token.is(Type.URL) && !token.text().isEmpty() && !token.text().startsWith("/")) {
                result.set(i, CssToken.of(Type.URL, folder + token.text()));
            }
        }
        return result;
    }

    /** Whether styles with this {@code media} attribute are for the window. */
    public boolean isForWindow(String media) {
        return MediaQuery.matches(CssTokenizer.tokenize(media), windowWidth);
    }

    /** @param folder where the style sheet is, compared to the page: empty, or a path with a slash at its end */
    private List<Rule> parseRules(List<CssToken> tokens, String folder, int depth) {
        List<Rule> rules = new ArrayList<>();
        boolean importsAllowed = true;
        int position = 0;
        while (position < tokens.size()) {
            CssToken token = tokens.get(position);
            if (token.is(Type.SPACE) || token.isSign("<!--") || token.isSign("-->")) {
                position++;
                continue;
            }
            int block = position;
            int end;
            if (token.is(Type.AT_KEYWORD)) {
                end = endOfStatement(tokens, position);
            } else {
                block = nextBlock(tokens, position);
                if (block == tokens.size()) {
                    break;
                }
                end = TokenLists.endOfComponent(tokens, block);
            }
            List<CssToken> statement = tokens.subList(position, end);
            if (!token.is(Type.AT_KEYWORD)) {
                addRule(statement, block - position, rules);
            } else if (token.text().equalsIgnoreCase("media") && depth < MAX_DEPTH) {
                int start = nextBlock(statement, 1);
                if (start < statement.size() && MediaQuery.matches(statement.subList(1, start), windowWidth)) {
                    rules.addAll(parseRules(contentOfBlock(statement, start), folder, depth + 1));
                }
            } else if (token.text().equalsIgnoreCase("import") && importsAllowed && depth < MAX_DEPTH) {
                rules.addAll(readImport(statement, folder, depth));
            }
            importsAllowed &= token.is(Type.AT_KEYWORD) && !token.text().equalsIgnoreCase("media");
            position = end;
        }
        return rules;
    }

    private static void addRule(List<CssToken> statement, int block, List<Rule> rules) {
        List<Selector> selectors = SelectorParser.parse(statement.subList(0, block));
        if (!selectors.isEmpty()) {
            rules.add(new Rule(selectors, parseDeclarations(contentOfBlock(statement, block))));
        }
    }

    /** Reads {@code @import "file.css" (min-width: 600px);} */
    private List<Rule> readImport(List<CssToken> statement, String folder, int depth) {
        List<CssToken> parts = new ArrayList<>(statement.subList(1, statement.size()));
        parts.removeIf(part -> part.is(Type.SPACE) || part.isSign(";"));
        boolean hasAddress = !parts.isEmpty() && (parts.get(0).is(Type.STRING) || parts.get(0).is(Type.URL));
        if (!hasAddress || !MediaQuery.matches(parts.subList(1, parts.size()), windowWidth) || imports == MAX_IMPORTS) {
            return List.of();
        }
        imports++;
        return parseStyleFile((parts.get(0).is(Type.STRING) ? folder : "") + parts.get(0).text(), depth + 1);
    }

    /** The position of the next opening brace, or the end. */
    private static int nextBlock(List<CssToken> tokens, int start) {
        int position = start;
        while (position < tokens.size() && !tokens.get(position).isSign("{")) {
            position = TokenLists.endOfComponent(tokens, position);
        }
        return position;
    }

    /** What is between the braces. The last one can be missing at the end of the style sheet. */
    private static List<CssToken> contentOfBlock(List<CssToken> statement, int block) {
        int end = statement.size();
        return statement.subList(block + 1, end - 1 > block && statement.get(end - 1).isSign("}") ? end - 1 : end);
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
