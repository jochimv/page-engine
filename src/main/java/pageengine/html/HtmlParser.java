package pageengine.html;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Builds the tree of elements. Every source gives a tree: missing end tags are added, and end tags that fit nothing are
 * ignored. The tree always has a {@code html} element with a {@code head} and a {@code body}.
 */
public final class HtmlParser {

    /** Deeper elements become siblings, so that code that walks the tree can be recursive. */
    static final int MAX_DEPTH = 512;

    private static final Set<String> HEAD_ELEMENTS =
            Set.of("base", "link", "meta", "script", "style", "title");
    private static final Set<String> VOID_ELEMENTS = Set.of("area", "base", "br", "col", "embed", "hr", "img", "input",
            "link", "meta", "param", "source", "track", "wbr");
    private static final Set<String> HEADINGS = Set.of("h1", "h2", "h3", "h4", "h5", "h6");
    private static final Set<String> CLOSE_PARAGRAPH = Set.of("address", "article", "aside", "blockquote", "center",
            "dd", "details", "dialog", "dir", "div", "dl", "dt", "fieldset", "figcaption", "figure", "footer", "form",
            "h1", "h2", "h3", "h4", "h5", "h6", "header", "hgroup", "hr", "li", "main", "menu", "nav", "ol", "p", "pre",
            "search", "section", "summary", "table", "ul");
    /** An end tag does not close elements outside of these. */
    private static final Set<String> SCOPE_LIMITS =
            Set.of("button", "caption", "html", "object", "table", "td", "template", "th");
    /** The end tag of an inline element does not close these. */
    private static final Set<String> BLOCKS = union(CLOSE_PARAGRAPH, SCOPE_LIMITS,
            Set.of("body", "tbody", "tfoot", "thead", "tr"));
    private static final Set<String> LIST_ITEM_LIMITS = union(SCOPE_LIMITS, Set.of("ol", "ul"));

    /** A new item closes the one before it, even from inside of these three, but not from inside of other blocks. */
    private static final Set<String> NEXT_ITEM_LIMITS = BLOCKS.stream()
            .filter(name -> !Set.of("address", "div", "p").contains(name)).collect(Collectors.toUnmodifiableSet());

    private final Element html = new Element("html", new LinkedHashMap<>());
    private final Element head = new Element("head", new LinkedHashMap<>());
    private final Element body = new Element("body", new LinkedHashMap<>());
    /** The elements that are open, from the outermost to the innermost. */
    private final List<Element> open = new ArrayList<>(List.of(html));
    private boolean inBody;

    private HtmlParser() {
        html.append(head);
        html.append(body);
    }

    /** Returns the {@code html} element. */
    public static Element parse(String source) {
        HtmlParser parser = new HtmlParser();
        HtmlTokenizer tokenizer = new HtmlTokenizer(source);
        for (Token token = tokenizer.next(); token != null; token = tokenizer.next()) {
            switch (token) {
                case Token.StartTag tag -> parser.startTag(tag.name(), tag.attributes());
                case Token.EndTag tag -> parser.endTag(tag.name());
                case Token.Characters characters -> parser.text(characters.text());
            }
        }
        return parser.html;
    }

    private void text(String text) {
        if (!inBody && current() == html) {
            text = text.replaceFirst("^[ \t\n\f\r]+", "");
            if (text.isEmpty()) {
                return;
            }
            startBody();
        }
        current().appendText(text);
    }

    private void startTag(String name, Map<String, String> attributes) {
        switch (name) {
            case "html" -> html.addMissingAttributes(attributes);
            case "head" -> {
            }
            case "body" -> {
                startBody();
                body.addMissingAttributes(attributes);
            }
            default -> {
                if (!inBody && current() == html && HEAD_ELEMENTS.contains(name)) {
                    open.add(head);
                    insert(name, attributes);
                    open.remove(head);
                } else {
                    startBody();
                    closeForStartTag(name);
                    insert(name, attributes);
                }
            }
        }
    }

    private void startBody() {
        if (!inBody) {
            inBody = true;
            closeFrom(1);
            open.add(body);
        }
    }

    private void insert(String name, Map<String, String> attributes) {
        if (open.size() >= MAX_DEPTH) {
            closeFrom(MAX_DEPTH - 1);
        }
        Element element = new Element(name, attributes);
        current().append(element);
        if (!VOID_ELEMENTS.contains(name)) {
            open.add(element);
        }
    }

    private void closeForStartTag(String name) {
        if (CLOSE_PARAGRAPH.contains(name)) {
            switch (name) {
                case "li" -> close(Set.of("li"), NEXT_ITEM_LIMITS);
                case "dd", "dt" -> close(Set.of("dd", "dt"), NEXT_ITEM_LIMITS);
                default -> {
                }
            }
            close(Set.of("p"), SCOPE_LIMITS);
            if (HEADINGS.contains(name) && HEADINGS.contains(current().name())) {
                closeFrom(open.size() - 1);
            }
            return;
        }
        switch (name) {
            case "option", "optgroup" -> {
                if (current().name().equals("option")) {
                    closeFrom(open.size() - 1);
                }
            }
            case "td", "th" -> close(Set.of("td", "th"), Set.of("table", "tr"));
            case "tr" -> close(Set.of("tr"), Set.of("table"));
            case "tbody", "tfoot", "thead" -> close(Set.of("tbody", "tfoot", "thead"), Set.of("table"));
            default -> {
            }
        }
    }

    private void endTag(String name) {
        switch (name) {
            case "html", "body", "head" -> {
            }
            case "br" -> startTag("br", new LinkedHashMap<>());
            case "p" -> {
                if (inBody && !close(Set.of("p"), SCOPE_LIMITS)) {
                    insert("p", new LinkedHashMap<>());
                    close(Set.of("p"), SCOPE_LIMITS);
                }
            }
            case "li" -> close(Set.of("li"), LIST_ITEM_LIMITS);
            case "table", "tbody", "tfoot", "thead", "tr" -> close(Set.of(name), Set.of("table"));
            default -> {
                if (HEADINGS.contains(name)) {
                    close(HEADINGS, SCOPE_LIMITS);
                } else {
                    close(Set.of(name), BLOCKS.contains(name) ? SCOPE_LIMITS : BLOCKS);
                }
            }
        }
    }

    /** Closes the innermost open element with one of the names, unless a limit comes first. */
    private boolean close(Set<String> names, Set<String> limits) {
        for (int i = open.size() - 1; i > 0; i--) {
            String name = open.get(i).name();
            if (names.contains(name)) {
                closeFrom(i);
                return true;
            }
            if (limits.contains(name)) {
                return false;
            }
        }
        return false;
    }

    private void closeFrom(int index) {
        open.subList(index, open.size()).clear();
    }

    private Element current() {
        return open.get(open.size() - 1);
    }

    @SafeVarargs
    private static Set<String> union(Set<String>... sets) {
        Set<String> all = new HashSet<>();
        for (Set<String> set : sets) {
            all.addAll(set);
        }
        return Set.copyOf(all);
    }
}
