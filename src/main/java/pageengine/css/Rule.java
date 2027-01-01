package pageengine.css;

import java.util.List;

public record Rule(List<Selector> selectors, List<Declaration> declarations) {
}
