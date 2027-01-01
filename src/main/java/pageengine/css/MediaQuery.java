package pageengine.css;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import pageengine.css.CssToken.Type;

/** Decides if the styles in {@code @media} are for a window of a certain width. */
final class MediaQuery {

    private static final double EM = 16;

    private final List<CssToken> tokens;
    private final double windowWidth;
    private int position;

    private MediaQuery(List<CssToken> tokens, double windowWidth) {
        this.tokens = tokens.stream().filter(token -> !token.is(Type.SPACE)).toList();
        this.windowWidth = windowWidth;
    }

    /** Whether one of the queries between the commas matches. An empty list always does. */
    static boolean matches(List<CssToken> tokens, double windowWidth) {
        MediaQuery query = new MediaQuery(tokens, windowWidth);
        if (query.tokens.isEmpty()) {
            return true;
        }
        boolean matches = false;
        do {
            Boolean result = query.readQuery();
            matches |= result != null && result && query.isAtEnd();
            while (!query.isAtEnd()) {
                query.position++;
            }
        } while (query.skipSign(","));
        return matches;
    }

    /** Returns null if the query is not understood. */
    private Boolean readQuery() {
        boolean not = skipIdent("not");
        if (!not) {
            skipIdent("only");
        }
        boolean matches = true;
        boolean first = true;
        do {
            Boolean condition = at("(") ? readWidth() : first ? readMediaType() : null;
            if (condition == null) {
                return null;
            }
            matches &= condition;
            first = false;
        } while (skipIdent("and"));
        return matches != not;
    }

    private Boolean readMediaType() {
        if (position == tokens.size() || !tokens.get(position).is(Type.IDENT)) {
            return null;
        }
        CssToken name = tokens.get(position++);
        return name.isIdent("all") || name.isIdent("screen");
    }

    /** Reads {@code (min-width: 600px)} and the like. */
    private Boolean readWidth() {
        skipSign("(");
        if (position + 4 > tokens.size()) {
            return null;
        }
        String name = tokens.get(position++).text().toLowerCase(Locale.ROOT);
        if (!skipSign(":") || !(ValueParser.length(tokens.subList(position, position + 1))
                instanceof Value.Length(double amount, Unit unit))) {
            return null;
        }
        position++;
        Double px = Map.of(Unit.PX, amount, Unit.EM, amount * EM, Unit.REM, amount * EM).get(unit);
        if (px == null || !skipSign(")")) {
            return null;
        }
        return switch (name) {
            case "width" -> windowWidth == px;
            case "min-width" -> windowWidth >= px;
            case "max-width" -> windowWidth <= px;
            default -> null;
        };
    }

    private boolean isAtEnd() {
        return position == tokens.size() || at(",");
    }

    private boolean at(String sign) {
        return position < tokens.size() && tokens.get(position).isSign(sign);
    }

    private boolean skipSign(String sign) {
        boolean found = at(sign);
        position += found ? 1 : 0;
        return found;
    }

    private boolean skipIdent(String name) {
        boolean found = position < tokens.size() && tokens.get(position).isIdent(name);
        position += found ? 1 : 0;
        return found;
    }
}
