package pageengine.style;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import pageengine.css.CssParser;
import pageengine.css.Declaration;
import pageengine.css.Property;
import pageengine.css.Rule;
import pageengine.css.Selector;
import pageengine.css.Value;
import pageengine.html.Element;
import pageengine.html.Node;

/** Finds out which declarations win for an element: those of the page over the default ones, then by specificity and order. */
public final class StyleResolver {

    private static final List<Rule> DEFAULT_RULES = loadDefaultRules();

    private final List<Rule> pageRules = new ArrayList<>();

    /** Collects the rules from all {@code style} elements of the page. */
    public StyleResolver(Element html) {
        collectRules(html);
    }

    private void collectRules(Element element) {
        if (element.name().equals("style")) {
            pageRules.addAll(CssParser.parseStyleSheet(element.textContent()));
            return;
        }
        for (Node child : element.children()) {
            if (child instanceof Element childElement) {
                collectRules(childElement);
            }
        }
    }

    /** @param parent the style of the parent element, or null for the root */
    public Style resolve(Element element, Style parent) {
        List<Declaration> fromPage = matching(pageRules, element);
        String attribute = element.attribute("style");
        if (attribute != null) {
            fromPage.addAll(CssParser.parseStyleAttribute(attribute));
        }
        Map<Property, Value> winners = new EnumMap<>(Property.class);
        apply(matching(DEFAULT_RULES, element), false, winners);
        apply(fromPage, false, winners);
        apply(fromPage, true, winners);
        return StyleComputer.compute(winners, parent == null ? Style.INITIAL : parent);
    }

    private static void apply(List<Declaration> declarations, boolean important, Map<Property, Value> winners) {
        for (Declaration declaration : declarations) {
            if (declaration.important() == important) {
                winners.put(declaration.property(), declaration.value());
            }
        }
    }

    /** The declarations of all rules for the element, the strongest last. */
    private static List<Declaration> matching(List<Rule> rules, Element element) {
        record Match(int specificity, Rule rule) {
        }
        List<Match> matches = new ArrayList<>();
        for (Rule rule : rules) {
            OptionalInt specificity = rule.selectors().stream()
                    .filter(selector -> selector.matches(element))
                    .mapToInt(Selector::specificity)
                    .max();
            if (specificity.isPresent()) {
                matches.add(new Match(specificity.getAsInt(), rule));
            }
        }
        matches.sort(Comparator.comparingInt(Match::specificity));
        List<Declaration> declarations = new ArrayList<>();
        matches.forEach(match -> declarations.addAll(match.rule().declarations()));
        return declarations;
    }

    private static List<Rule> loadDefaultRules() {
        try (InputStream file = StyleResolver.class.getResourceAsStream("default.css")) {
            return CssParser.parseStyleSheet(new String(file.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
