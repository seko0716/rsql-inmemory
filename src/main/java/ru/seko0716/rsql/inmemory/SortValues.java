package ru.seko0716.rsql.inmemory;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

/**
 * Ordering of values taken from objects. {@code null} is the lowest value (H2 default), so it comes first
 * when ascending and last when descending.
 */
final class SortValues {

    private SortValues() {
    }

    static int compare(Object left, Object right, boolean ignoreCase) {
        if (left == null || right == null) {
            return left == null ? (right == null ? 0 : -1) : 1;
        }
        if (left instanceof Boolean l && right instanceof Boolean r) {
            return Boolean.compare(l, r);
        }
        if (left instanceof Number l && right instanceof Number r) {
            return toBigDecimal(l).compareTo(toBigDecimal(r));
        }
        if (left instanceof String l && right instanceof String r) {
            OptionalInt temporal = TemporalValues.compareValues(l, r);
            if (temporal.isPresent()) {
                return temporal.getAsInt();
            }
            return ignoreCase ? lower(l).compareTo(lower(r)) : l.compareTo(r);
        }
        return textual(left).compareTo(textual(right));
    }

    /**
     * One sort value per object for a path that may reach several values (collections):
     * the smallest for ascending, the largest for descending.
     */
    static Object representative(List<Object> values, boolean ascending, boolean ignoreCase) {
        return ascending
                ? Collections.min(values, (a, b) -> compare(a, b, ignoreCase))
                : Collections.max(values, (a, b) -> compare(a, b, ignoreCase));
    }

    static String textual(Object value) {
        if (value instanceof BigDecimal number) {
            return number.toPlainString();
        }
        return String.valueOf(value);
    }

    private static BigDecimal toBigDecimal(Number number) {
        return number instanceof BigDecimal decimal ? decimal : new BigDecimal(number.toString());
    }

    private static String lower(String value) {
        return value.toLowerCase(Locale.ROOT);
    }
}
