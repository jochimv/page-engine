package pageengine.css;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import pageengine.css.CssToken.Type;

/** Reads the selectors in front of a rule. */
final class SelectorParser {

    private final List<CssToken> tokens;
    private int position;

    private SelectorParser(List<CssToken> tokens) {
        this.tokens = tokens;
    }

    /** Returns an empty list if any of the selectors is not understood, because then the whole rule does not count. */
    static List<Selector> parse(List<CssToken> tokens) {
        SelectorParser parser = new SelectorParser(tokens);
        List<Selector> selectors = new ArrayList<>();
        do {
            Selector selector = parser.readSelector();
            if (selector == null) {
                return List.of();
            }
            selectors.add(selector);
        } while (parser.skipSign(","));
        return parser.position == tokens.size() ? selectors : List.of();
    }

    private Selector readSelector() {
        List<Selector.Step> steps = new ArrayList<>();
        skipSpace();
        boolean child = false;
        while (true) {
            Compound compound = readCompound();
            if (compound == null) {
                return null;
            }
            steps.add(new Selector.Step(compound, child));
            boolean space = skipSpace();
            child = skipSign(">");
            if (child) {
                skipSpace();
            } else if (!space || position == tokens.size() || tokens.get(position).isSign(",")) {
                return new Selector(steps);
            }
        }
    }

    private Compound readCompound() {
        int start = position;
        String name = null;
        Set<String> ids = new HashSet<>();
        Set<String> classes = new HashSet<>();
        if (!skipSign("*") && at(Type.IDENT)) {
            name = tokens.get(position++).text().toLowerCase(Locale.ROOT);
        }
        while (true) {
            if (at(Type.ID)) {
                ids.add(tokens.get(position++).text());
            } else if (skipSign(".")) {
                if (!at(Type.IDENT)) {
                    return null;
                }
                classes.add(tokens.get(position++).text());
            } else {
                return position == start ? null : new Compound(name, ids, classes);
            }
        }
    }

    private boolean at(Type type) {
        return position < tokens.size() && tokens.get(position).is(type);
    }

    private boolean skipSign(String sign) {
        boolean found = position < tokens.size() && tokens.get(position).isSign(sign);
        if (found) {
            position++;
        }
        return found;
    }

    private boolean skipSpace() {
        boolean found = at(Type.SPACE);
        if (found) {
            position++;
        }
        return found;
    }
}
