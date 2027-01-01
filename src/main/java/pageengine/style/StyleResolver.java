package pageengine.style;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import pageengine.css.CssParser;
import pageengine.css.Declaration;
import pageengine.css.Property;
import pageengine.css.Rule;
import pageengine.css.Value;
import pageengine.html.Element;
import pageengine.html.Node;

/** Finds out which declarations win for an element: those of the page over the default ones, then by specificity and order. */
public final class StyleResolver {

    private static final List<Rule> DEFAULT_RULES = loadDefaultRules();

    private final RuleSet defaultRules = new RuleSet();
    private final RuleSet pageRules = new RuleSet();
    private final Viewport viewport;
    private Style root;

    /** Collects the rules from all {@code style} elements of the page. */
    public StyleResolver(Element html, Viewport viewport) {
        this.viewport = viewport;
        defaultRules.add(DEFAULT_RULES);
        collectRules(html);
    }

    private void collectRules(Element element) {
        if (element.name().equals("style")) {
            pageRules.add(CssParser.parseStyleSheet(element.textContent()));
            return;
        }
        for (Node child : element.children()) {
            if (child instanceof Element childElement) {
                collectRules(childElement);
            }
        }
    }

    /** @param parent the style of the parent element, or null for the root, which has to come first */
    public Style resolve(Element element, Style parent) {
        List<Declaration> fromPage = pageRules.declarationsFor(element);
        String attribute = element.attribute("style");
        if (attribute != null) {
            fromPage.addAll(CssParser.parseStyleAttribute(attribute));
        }
        Map<Property, Value> winners = new EnumMap<>(Property.class);
        apply(defaultRules.declarationsFor(element), false, winners);
        apply(fromPage, false, winners);
        apply(fromPage, true, winners);
        Style style = StyleComputer.compute(winners, parent, parent == null ? null : root, viewport);
        if (parent == null) {
            root = style;
        }
        return style;
    }

    private static void apply(List<Declaration> declarations, boolean important, Map<Property, Value> winners) {
        for (Declaration declaration : declarations) {
            if (declaration.important() == important) {
                winners.put(declaration.property(), declaration.value());
            }
        }
    }

    private static List<Rule> loadDefaultRules() {
        try (InputStream file = StyleResolver.class.getResourceAsStream("default.css")) {
            return CssParser.parseStyleSheet(new String(file.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
