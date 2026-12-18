package ru.seko0716.rsql.inmemory;

import static io.github.perplexhub.rsql.RSQLOperators.BETWEEN;
import static io.github.perplexhub.rsql.RSQLOperators.EQUAL;
import static io.github.perplexhub.rsql.RSQLOperators.GREATER_THAN;
import static io.github.perplexhub.rsql.RSQLOperators.GREATER_THAN_OR_EQUAL;
import static io.github.perplexhub.rsql.RSQLOperators.IGNORE_CASE;
import static io.github.perplexhub.rsql.RSQLOperators.IGNORE_CASE_LIKE;
import static io.github.perplexhub.rsql.RSQLOperators.IGNORE_CASE_NOT_LIKE;
import static io.github.perplexhub.rsql.RSQLOperators.IN;
import static io.github.perplexhub.rsql.RSQLOperators.IS_NULL;
import static io.github.perplexhub.rsql.RSQLOperators.LESS_THAN;
import static io.github.perplexhub.rsql.RSQLOperators.LESS_THAN_OR_EQUAL;
import static io.github.perplexhub.rsql.RSQLOperators.LIKE;
import static io.github.perplexhub.rsql.RSQLOperators.NOT_BETWEEN;
import static io.github.perplexhub.rsql.RSQLOperators.NOT_EQUAL;
import static io.github.perplexhub.rsql.RSQLOperators.NOT_IN;
import static io.github.perplexhub.rsql.RSQLOperators.NOT_LIKE;
import static io.github.perplexhub.rsql.RSQLOperators.NOT_NULL;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import cz.jirutka.rsql.parser.ast.ComparisonOperator;
import io.github.perplexhub.rsql.ConversionException;

/**
 * Applies a single RSQL operator to a single value using SQL semantics:
 * SQL NULL never matches a value comparison, only {@code =isnull=} and {@code =isnotnull=} see it.
 */
final class ValueMatcher {

    private final boolean strictEquality;
    private final Character likeEscapeCharacter;

    ValueMatcher(boolean strictEquality, Character likeEscapeCharacter) {
        this.strictEquality = strictEquality;
        this.likeEscapeCharacter = likeEscapeCharacter;
    }

    /**
     * @param value a Java value from {@link JsonValues}; {@code null} means SQL NULL
     * @param arguments RSQL arguments, still raw text
     */
    boolean matches(ComparisonOperator operator, Object value, List<String> arguments) {
        if (operator.equals(IS_NULL)) {
            return value == null;
        }
        if (operator.equals(NOT_NULL)) {
            return value != null;
        }
        if (value == null) {
            return false;
        }
        String argument = arguments.get(0);
        if (operator.equals(EQUAL)) {
            return equalsWithWildcards(value, argument);
        }
        if (operator.equals(NOT_EQUAL)) {
            return !equalsWithWildcards(value, argument);
        }
        if (operator.equals(IN)) {
            return arguments.stream().anyMatch(a -> compare(value, a) == 0);
        }
        if (operator.equals(NOT_IN)) {
            return arguments.stream().noneMatch(a -> compare(value, a) == 0);
        }
        if (operator.equals(BETWEEN)) {
            return compare(value, arguments.get(0)) >= 0 && compare(value, arguments.get(1)) <= 0;
        }
        if (operator.equals(NOT_BETWEEN)) {
            return compare(value, arguments.get(0)) < 0 || compare(value, arguments.get(1)) > 0;
        }
        return matchesTextualOrComparable(operator, value, argument);
    }

    private boolean matchesTextualOrComparable(ComparisonOperator operator, Object value, String argument) {
        if (operator.equals(LIKE)) {
            return containsLike(textual(value), argument, false);
        }
        if (operator.equals(NOT_LIKE)) {
            return !containsLike(textual(value), argument, false);
        }
        if (operator.equals(IGNORE_CASE_LIKE)) {
            return containsLike(textual(value), argument, true);
        }
        if (operator.equals(IGNORE_CASE_NOT_LIKE)) {
            return !containsLike(textual(value), argument, true);
        }
        if (operator.equals(IGNORE_CASE)) {
            return upper(textual(value)).equals(upper(argument));
        }
        if (operator.equals(GREATER_THAN)) {
            return compare(value, argument) > 0;
        }
        if (operator.equals(GREATER_THAN_OR_EQUAL)) {
            return compare(value, argument) >= 0;
        }
        if (operator.equals(LESS_THAN)) {
            return compare(value, argument) < 0;
        }
        if (operator.equals(LESS_THAN_OR_EQUAL)) {
            return compare(value, argument) <= 0;
        }
        throw new IllegalArgumentException("Unknown operator: " + operator);
    }


    /**
     * {@code ==} on strings: {@code *} is a wildcard, {@code ^} ignores case; disabled by strict equality.
     */
    private boolean equalsWithWildcards(Object value, String argument) {
        if (value instanceof String text && TemporalValues.isTemporal(argument)) {
            return TemporalValues.tryCompare(text, argument).stream().anyMatch(c -> c == 0);
        }
        if (!(value instanceof String text)) {
            return compare(value, argument) == 0;
        }
        if (strictEquality) {
            return text.equals(argument);
        }
        boolean hasStar = argument.contains("*");
        boolean hasCaret = argument.contains("^");
        if (hasStar && hasCaret) {
            return LikePattern.matches(upper(text), upper(argument.replace('*', '%').replace("^", "")), likeEscapeCharacter);
        }
        if (hasStar) {
            return LikePattern.matches(text, argument.replace('*', '%'), likeEscapeCharacter);
        }
        if (hasCaret) {
            return upper(text).equals(upper(argument.replace("^", "")));
        }
        return text.equals(argument);
    }

    /**
     * {@code =like=} and friends: the argument is a substring pattern, i.e. {@code %argument%}.
     */
    private boolean containsLike(String text, String argument, boolean ignoreCase) {
        String pattern = "%" + argument + "%";
        return ignoreCase
                ? LikePattern.matches(upper(text), upper(pattern), likeEscapeCharacter)
                : LikePattern.matches(text, pattern, likeEscapeCharacter);
    }

    /**
     * Compares the value with the RSQL argument, converting the argument to the value's type.
     */
    private static int compare(Object value, String argument) {
        if (value instanceof BigDecimal number) {
            return number.compareTo(toBigDecimal(argument));
        }
        if (value instanceof Boolean bool) {
            return Boolean.compare(bool, toBoolean(argument));
        }
        if (value instanceof String text && TemporalValues.isTemporal(argument)) {
            return TemporalValues.compare(text, argument);
        }
        return textual(value).compareTo(argument);
    }

    private static BigDecimal toBigDecimal(String argument) {
        try {
            return new BigDecimal(argument.trim());
        } catch (NumberFormatException e) {
            throw new ConversionException(
                    String.format("Failed to convert %s to %s type", argument, BigDecimal.class.getName()), e);
        }
    }

    private static boolean toBoolean(String argument) {
        if ("true".equalsIgnoreCase(argument)) {
            return true;
        }
        if ("false".equalsIgnoreCase(argument)) {
            return false;
        }
        throw new ConversionException(
                String.format("Failed to convert %s to %s type", argument, Boolean.class.getName()), null);
    }

    private static String textual(Object value) {
        if (value instanceof BigDecimal number) {
            return number.toPlainString();
        }
        return String.valueOf(value);
    }

    private static String upper(String value) {
        return value.toUpperCase(Locale.ROOT);
    }
}
