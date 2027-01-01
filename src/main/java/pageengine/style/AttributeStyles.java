package pageengine.style;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import pageengine.css.CssParser;
import pageengine.css.Declaration;
import pageengine.html.Element;

/** Styles that an element gets from attributes other than {@code style}. Every rule of the page wins over them. */
final class AttributeStyles {

    private static final Pattern SIZE = Pattern.compile("\\s*(\\d{1,9}(?:\\.\\d{1,9})?)(%?).*", Pattern.DOTALL);

    private AttributeStyles() {
    }

    static List<Declaration> of(Element element) {
        List<Declaration> declarations = new ArrayList<>();
        if (element.name().equals("img")) {
            addSize(element, "width", declarations);
            addSize(element, "height", declarations);
        }
        return declarations;
    }

    private static void addSize(Element element, String name, List<Declaration> declarations) {
        String value = element.attribute(name);
        Matcher size = SIZE.matcher(value == null ? "" : value);
        if (size.matches()) {
            String unit = size.group(2).isEmpty() ? "px" : "%";
            declarations.addAll(CssParser.parseStyleAttribute(name + ":" + size.group(1) + unit));
        }
    }
}
