package pageengine;

import java.util.Locale;
import pageengine.font.TextFont;
import pageengine.html.Element;
import pageengine.layout.BlockBox;
import pageengine.layout.Content;
import pageengine.layout.Fragment;
import pageengine.layout.Line;
import pageengine.layout.Paragraph;

/** Writes the boxes of a page as text, one in each line, indented below the box that contains them. */
final class BoxPrinter {

    private final StringBuilder output = new StringBuilder();

    private BoxPrinter() {
    }

    /** @param root may be null for a page that is not displayed */
    static String print(BlockBox root) {
        BoxPrinter printer = new BoxPrinter();
        if (root != null) {
            printer.printBlock(root, 0);
        }
        return printer.output.toString();
    }

    private void printBlock(BlockBox box, int depth) {
        print(depth, "block " + describe(box.element()), box.x(), box.y(), box.width(), box.height());
        if (box.marker() != null) {
            printFragment(box.marker(), depth + 1);
        }
        for (Content content : box.contents()) {
            switch (content) {
                case BlockBox child -> printBlock(child, depth + 1);
                case Paragraph paragraph -> paragraph.lines().forEach(line -> printLine(line, depth + 1));
            }
        }
    }

    private void printLine(Line line, int depth) {
        print(depth, "line", line.x(), line.y(), line.width(), line.height());
        line.fragments().forEach(fragment -> printFragment(fragment, depth + 1));
    }

    private void printFragment(Fragment fragment, int depth) {
        switch (fragment) {
            case Fragment.Inline inline -> print(depth, "inline " + describe(inline.element()),
                    inline.x(), inline.y(), inline.width(), inline.height());
            case Fragment.Text text -> {
                TextFont font = text.style().font();
                print(depth, "text \"" + text.text() + "\"", text.x(), text.baseline() - font.ascent(), text.width(),
                        font.ascent() + font.descent());
            }
            case Fragment.Box(BlockBox box) -> printBlock(box, depth);
            case Fragment.Symbol symbol -> print(depth, symbol.type().name().toLowerCase(Locale.ROOT),
                    symbol.x(), symbol.y(), symbol.size(), symbol.size());
        }
    }

    private static String describe(Element element) {
        StringBuilder text = new StringBuilder(element.name());
        if (element.id() != null) {
            text.append('#').append(element.id());
        }
        element.classes().stream().sorted().forEach(name -> text.append('.').append(name));
        return text.toString();
    }

    private void print(int depth, String name, double x, double y, double width, double height) {
        output.append("  ".repeat(depth)).append(String.format(Locale.ROOT, "%s at %s,%s size %sx%s%n",
                name, number(x), number(y), number(width), number(height)));
    }

    /** At most two digits after the point, and none that are not needed. */
    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value).replaceFirst("\\.?0+$", "");
        return text.equals("-0") ? "0" : text;
    }
}
