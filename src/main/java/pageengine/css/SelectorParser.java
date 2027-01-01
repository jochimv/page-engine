package pageengine.css;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import pageengine.css.CssToken.Type;

/** Reads the selectors in front of a rule. */
final class SelectorParser {

    /** The numbers in it always have a sign, so a sign that is a token of its own is followed by a plus. */
    private static final Pattern NTH_FORMULA = Pattern.compile(
            "(?:(?<step>[+-]?[0-9]{0,9})n)?\\s*(?<offset>[+-]\\s*\\+?[0-9]{1,9})?");

    private static final Compound ANY_ELEMENT = new Compound(null, Set.of(), Set.of(), List.of());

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
        Selector.Relation relation = Selector.Relation.DESCENDANT;
        PseudoElement pseudoElement = null;
        while (relation != null) {
            Compound compound = atPseudoElement() ? ANY_ELEMENT : readCompound();
            if (compound == null || steps.size() == Selector.MAX_STEPS) {
                return null;
            }
            steps.add(new Selector.Step(compound, relation));
            if (atPseudoElement()) {
                pseudoElement = readPseudoElement();
                skipSpace();
                return pseudoElement == null ? null : new Selector(steps, pseudoElement);
            }
            relation = readRelation();
        }
        return new Selector(steps, null);
    }

    /** They start with two colons, but the two that the engine knows can also have a single one. */
    private boolean atPseudoElement() {
        return atSign(":") && position + 1 < tokens.size() && (tokens.get(position + 1).isSign(":")
                || tokens.get(position + 1).is(Type.IDENT) && PseudoElement.named(tokens.get(position + 1).text()) != null);
    }

    private PseudoElement readPseudoElement() {
        skipSign(":");
        skipSign(":");
        return at(Type.IDENT) ? PseudoElement.named(tokens.get(position++).text()) : null;
    }

    /** Returns null at the end of the selector. */
    private Selector.Relation readRelation() {
        boolean space = skipSpace();
        Selector.Relation relation = skipSign(">") ? Selector.Relation.CHILD
                : skipSign("+") ? Selector.Relation.NEXT_SIBLING
                : skipSign("~") ? Selector.Relation.LATER_SIBLING : null;
        if (relation != null) {
            skipSpace();
            return relation;
        }
        boolean atEnd = position == tokens.size() || tokens.get(position).isSign(",") || tokens.get(position).isSign(")");
        return space && !atEnd ? Selector.Relation.DESCENDANT : null;
    }

    private Compound readCompound() {
        int start = position;
        String name = null;
        Set<String> ids = new HashSet<>();
        Set<String> classes = new HashSet<>();
        List<Condition> conditions = new ArrayList<>();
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
            } else if (atSign("[") || atSign(":") && !atPseudoElement()) {
                Condition condition = skipSign("[") ? readAttribute() : readPseudoClass();
                if (condition == null) {
                    return null;
                }
                conditions.add(condition);
            } else {
                return position == start ? null : new Compound(name, ids, classes, conditions);
            }
        }
    }

    /** Reads what comes after the opening bracket, such as {@code title="x"]}. */
    private Condition readAttribute() {
        skipSpace();
        if (!at(Type.IDENT)) {
            return null;
        }
        String name = tokens.get(position++).text().toLowerCase(Locale.ROOT);
        skipSpace();
        if (skipSign("]")) {
            return new Condition.Attribute(name, null, null, false);
        }
        String operator = "";
        for (String sign : List.of("~", "|", "^", "$", "*")) {
            if (operator.isEmpty() && skipSign(sign)) {
                operator = sign;
            }
        }
        if (!skipSign("=")) {
            return null;
        }
        skipSpace();
        if (!at(Type.IDENT) && !at(Type.STRING)) {
            return null;
        }
        String value = tokens.get(position++).text();
        skipSpace();
        boolean ignoreCase = at(Type.IDENT) && tokens.get(position).isIdent("i");
        if (ignoreCase) {
            position++;
            skipSpace();
        }
        return skipSign("]") ? new Condition.Attribute(name, operator, value, ignoreCase) : null;
    }

    private Condition readPseudoClass() {
        skipSign(":");
        if (at(Type.IDENT)) {
            return switch (tokens.get(position++).text().toLowerCase(Locale.ROOT)) {
                case "first-child" -> new Condition.NthChild(0, 1);
                case "last-child" -> new Condition.LastChild();
                case "root" -> new Condition.Root();
                // Links are never shown as visited.
                case "link", "any-link" -> new Condition.Link();
                default -> null;
            };
        }
        if (!at(Type.FUNCTION)) {
            return null;
        }
        String name = tokens.get(position++).text().toLowerCase(Locale.ROOT);
        skipSpace();
        return switch (name) {
            case "nth-child" -> readNthChild();
            case "not" -> readNot();
            default -> null;
        };
    }

    private Condition readNot() {
        List<Compound> compounds = new ArrayList<>();
        do {
            skipSpace();
            Compound compound = readCompound();
            if (compound == null) {
                return null;
            }
            compounds.add(compound);
            skipSpace();
        } while (skipSign(","));
        return skipSign(")") ? new Condition.Not(List.copyOf(compounds)) : null;
    }

    /** Reads {@code odd}, {@code even}, a number, or a formula such as {@code 2n + 1}. */
    private Condition readNthChild() {
        StringBuilder written = new StringBuilder();
        while (position < tokens.size() && !atSign(")")) {
            CssToken token = tokens.get(position++);
            written.append(switch (token.type()) {
                case NUMBER -> signed(token);
                case DIMENSION -> signed(token) + token.unit();
                default -> token.text();
            });
        }
        if (!skipSign(")")) {
            return null;
        }
        String formula = written.toString().strip().toLowerCase(Locale.ROOT);
        if (formula.equals("odd") || formula.equals("even")) {
            return new Condition.NthChild(2, formula.equals("odd") ? 1 : 0);
        }
        Matcher matcher = NTH_FORMULA.matcher(formula);
        if (formula.isEmpty() || !matcher.matches()) {
            return null;
        }
        String step = matcher.group("step");
        String offset = matcher.group("offset");
        return new Condition.NthChild(
                step == null ? 0 : step.matches("[+-]?") ? Integer.parseInt(step + "1") : Integer.parseInt(step),
                offset == null ? 0 : Integer.parseInt(offset.replaceAll("[ +]", "")));
    }

    private static String signed(CssToken token) {
        return token.number() % 1 != 0 ? "?" : "%+d".formatted((long) token.number());
    }

    private boolean atSign(String sign) {
        return position < tokens.size() && tokens.get(position).isSign(sign);
    }

    private boolean at(Type type) {
        return position < tokens.size() && tokens.get(position).is(type);
    }

    private boolean skipSign(String sign) {
        boolean found = atSign(sign);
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
