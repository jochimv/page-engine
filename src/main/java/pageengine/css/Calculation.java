package pageengine.css;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import pageengine.css.CssToken.Type;

/** Works out {@code calc()} as far as possible. What is left is a sum of lengths and a percentage, or a plain number. */
final class Calculation {

    private static final int MAX_DEPTH = 100;

    /** Every part that is zero may be missing. A number cannot be added to the other parts. */
    private record Amount(double number, Map<Unit, Double> lengths, Double percentage) {

        boolean isNumber() {
            return lengths.isEmpty() && percentage == null;
        }

        Amount times(double factor) {
            Map<Unit, Double> scaled = new EnumMap<>(Unit.class);
            lengths.forEach((unit, length) -> scaled.put(unit, length * factor));
            return new Amount(number * factor, scaled, percentage == null ? null : (Double) (percentage * factor));
        }

        Amount plus(Amount other) {
            Map<Unit, Double> sum = new EnumMap<>(Unit.class);
            sum.putAll(lengths);
            other.lengths.forEach((unit, length) -> sum.merge(unit, length, Double::sum));
            Double percentages = percentage == null ? other.percentage
                    : (Double) (percentage + (other.percentage == null ? 0 : other.percentage));
            return new Amount(number + other.number, sum, percentages);
        }
    }

    private final List<CssToken> tokens;
    private int position;
    private int depth;

    private Calculation(List<CssToken> tokens) {
        this.tokens = tokens;
    }

    static boolean isCalculation(List<CssToken> component) {
        return component.get(0).is(Type.FUNCTION) && component.get(0).text().equalsIgnoreCase("calc");
    }

    /** Returns a number or a sum, or null if the calculation makes no sense. */
    static Value read(List<CssToken> component) {
        Calculation calculation = new Calculation(component);
        Amount amount = calculation.readValue();
        if (amount == null || calculation.position != component.size()) {
            return null;
        }
        return amount.isNumber() ? new Value.Number(amount.number)
                : new Value.Sum(amount.lengths, amount.percentage == null ? 0 : amount.percentage);
    }

    /** Reads up to the closing bracket. Plus and minus need spaces around them, or else they belong to a number. */
    private Amount readSum() {
        skipSpace();
        Amount sum = readProduct();
        while (sum != null) {
            boolean space = skipSpace();
            if (position == tokens.size() || skipSign(")")) {
                return sum;
            }
            boolean minus = skipSign("-");
            if (!space || !minus && !skipSign("+") || !skipSpace()) {
                return null;
            }
            Amount next = readProduct();
            if (next == null || next.isNumber() != sum.isNumber()) {
                return null;
            }
            sum = sum.plus(next.times(minus ? -1 : 1));
        }
        return null;
    }

    private Amount readProduct() {
        Amount product = readValue();
        while (product != null) {
            int start = position;
            skipSpace();
            boolean division = skipSign("/");
            if (!division && !skipSign("*")) {
                position = start;
                return product;
            }
            skipSpace();
            Amount next = readValue();
            if (next == null || division && (!next.isNumber() || next.number == 0)
                    || !next.isNumber() && !product.isNumber()) {
                return null;
            }
            product = division ? product.times(1 / next.number)
                    : next.isNumber() ? product.times(next.number) : next.times(product.number);
        }
        return null;
    }

    private Amount readValue() {
        if (position == tokens.size()) {
            return null;
        }
        List<CssToken> single = tokens.subList(position, position + 1);
        if (single.get(0).isSign("(") || isCalculation(single)) {
            position++;
            if (depth == MAX_DEPTH) {
                return null;
            }
            depth++;
            Amount inner = readSum();
            depth--;
            return inner;
        }
        position++;
        CssToken token = single.get(0);
        return switch (token.type()) {
            case NUMBER -> new Amount(token.number(), Map.of(), null);
            case PERCENTAGE -> new Amount(0, Map.of(), token.number());
            case DIMENSION -> ValueParser.length(single) instanceof Value.Length(double amount, Unit unit)
                    ? new Amount(0, Map.of(unit, amount), null) : null;
            default -> null;
        };
    }

    private boolean skipSign(String sign) {
        boolean found = position < tokens.size() && tokens.get(position).isSign(sign);
        position += found ? 1 : 0;
        return found;
    }

    private boolean skipSpace() {
        boolean found = position < tokens.size() && tokens.get(position).is(Type.SPACE);
        position += found ? 1 : 0;
        return found;
    }
}
