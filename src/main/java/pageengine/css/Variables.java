package pageengine.css;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import pageengine.css.CssToken.Type;

/** The values of the custom properties of one element. */
public final class Variables {

    public static final Variables NONE = new Variables(Map.of());

    /** Limits how large values can get by using each other many times. */
    private static final int MAX_TOKENS = 10_000;
    /** Limits how long a chain of variables can be that refer to each other. */
    private static final int MAX_DEPTH = 200;

    private final Map<String, List<CssToken>> values;

    private Variables(Map<String, List<CssToken>> values) {
        this.values = values;
    }

    /** The variables of a child with these declarations, the strongest last. */
    public Variables with(List<Declaration> declarations) {
        Map<String, List<CssToken>> written = new HashMap<>();
        for (boolean important : new boolean[] {false, true}) {
            for (Declaration declaration : declarations) {
                if (declaration instanceof Declaration.Custom custom && custom.important() == important) {
                    written.put(custom.name(), custom.value());
                }
            }
        }
        written.values().removeIf(value -> value.size() == 1 && value.get(0).isIdent("inherit"));
        return written.isEmpty() ? this : new Replacement(written).run();
    }

    /** Replaces the variables in a declaration. If that fails, its properties count as not set. */
    public List<Declaration> resolve(Declaration.WithVariables declaration) {
        List<CssToken> value = new Replacement(Map.of()).replace(declaration.value(), 0);
        List<Declaration> resolved = value == null ? List.of() : DeclarationParser.parse(declaration.name(), value);
        if (!resolved.isEmpty()) {
            return resolved.stream().map(known -> (Declaration) new Declaration.Known(
                    ((Declaration.Known) known).property(), ((Declaration.Known) known).value(), declaration.important()))
                    .toList();
        }
        return Property.allOf(declaration.name()).stream().map(property ->
                (Declaration) new Declaration.Known(property, new Value.Keyword("unset"), declaration.important())).toList();
    }

    static boolean areIn(List<CssToken> value) {
        return value.stream().anyMatch(Variables::startsVariable);
    }

    private static boolean startsVariable(CssToken token) {
        return token.is(Type.FUNCTION) && token.text().equalsIgnoreCase("var");
    }

    /** Replaces variables by their values, which can contain variables too. */
    private final class Replacement {

        private final Map<String, List<CssToken>> written;
        private final Map<String, List<CssToken>> finished = new HashMap<>(values);
        private final Set<String> started = new HashSet<>();

        Replacement(Map<String, List<CssToken>> written) {
            this.written = written;
        }

        Variables run() {
            written.keySet().forEach(name -> valueOf(name, 0));
            return new Variables(finished);
        }

        /** Returns null if the variable has no value, or if its value depends on itself. */
        private List<CssToken> valueOf(String name, int depth) {
            if (written.containsKey(name) && started.add(name)) {
                finished.remove(name);
                List<CssToken> value = written.get(name);
                boolean initial = value.size() == 1 && value.get(0).isIdent("initial");
                List<CssToken> replaced = initial ? null : replace(value, depth + 1);
                if (replaced != null) {
                    finished.put(name, replaced);
                }
            }
            return finished.get(name);
        }

        /** Returns null if a variable without a value and without a replacement is used. */
        private List<CssToken> replace(List<CssToken> value, int depth) {
            if (depth > MAX_DEPTH) {
                return null;
            }
            List<CssToken> result = new ArrayList<>();
            int position = 0;
            while (position < value.size()) {
                if (!startsVariable(value.get(position))) {
                    result.add(value.get(position++));
                    continue;
                }
                int end = TokenLists.endOfComponent(value, position);
                boolean closed = value.get(end - 1).isSign(")");
                List<CssToken> replacement = readVariable(value.subList(position + 1, closed ? end - 1 : end), depth);
                if (replacement == null || result.size() + replacement.size() > MAX_TOKENS) {
                    return null;
                }
                result.addAll(replacement);
                position = end;
            }
            return result;
        }

        /** @param arguments the name and, after a comma, what to use if the variable has no value */
        private List<CssToken> readVariable(List<CssToken> arguments, int depth) {
            List<CssToken> name = new ArrayList<>(arguments);
            List<CssToken> otherwise = null;
            for (int i = 0; i < arguments.size() && otherwise == null; i++) {
                if (arguments.get(i).isSign(",")) {
                    name = new ArrayList<>(arguments.subList(0, i));
                    otherwise = arguments.subList(i + 1, arguments.size());
                }
            }
            name.removeIf(token -> token.is(Type.SPACE));
            if (name.size() != 1 || !name.get(0).is(Type.IDENT) || !name.get(0).text().startsWith("--")) {
                return null;
            }
            List<CssToken> value = valueOf(name.get(0).text(), depth);
            return value != null || otherwise == null ? value : replace(otherwise, depth + 1);
        }
    }
}
