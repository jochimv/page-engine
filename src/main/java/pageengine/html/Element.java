package pageengine.html;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class Element implements Node {

    private final String name;
    private final Map<String, String> attributes;
    private final List<Node> children = new ArrayList<>();
    private Set<String> classes;
    private Element parent;

    public Element(String name, Map<String, String> attributes) {
        this.name = name;
        this.attributes = attributes;
    }

    public String name() {
        return name;
    }

    /** Returns null if the element does not have the attribute. */
    public String attribute(String attributeName) {
        return attributes.get(attributeName);
    }

    public String id() {
        return attribute("id");
    }

    public Set<String> classes() {
        if (classes == null) {
            classes = Pattern.compile("[ \t\n\f\r]+").splitAsStream(attributes.getOrDefault("class", ""))
                    .filter(name -> !name.isEmpty()).collect(Collectors.toUnmodifiableSet());
        }
        return classes;
    }

    public Element parent() {
        return parent;
    }

    public List<Node> children() {
        return Collections.unmodifiableList(children);
    }

    void append(Element child) {
        child.parent = this;
        children.add(child);
    }

    /** Joins the text with a text that comes directly before it. */
    void appendText(String text) {
        int last = children.size() - 1;
        if (last >= 0 && children.get(last) instanceof Text before) {
            children.set(last, new Text(before.content() + text));
        } else {
            children.add(new Text(text));
        }
    }

    /** Adds the attributes that the element does not have yet. */
    void addMissingAttributes(Map<String, String> more) {
        more.forEach(attributes::putIfAbsent);
        classes = null;
    }

    /** All text inside this element, without the tags. */
    public String textContent() {
        StringBuilder text = new StringBuilder();
        for (Node child : children) {
            text.append(child instanceof Element element ? element.textContent() : ((Text) child).content());
        }
        return text.toString();
    }
}
