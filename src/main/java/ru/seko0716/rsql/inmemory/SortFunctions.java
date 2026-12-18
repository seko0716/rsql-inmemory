package ru.seko0716.rsql.inmemory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import io.github.perplexhub.rsql.RSQLException;

/**
 * Functions usable in sort keys, the same set as rsql-jpa-specification supports in SQL for sorting in memory.
 */
final class SortFunctions {

    private SortFunctions() {
    }

    static void assertSupported(String name, int argumentCount) {
        switch (name) {
            case "upper", "lower" -> requireArguments(name, argumentCount, 1, 1);
            case "concat", "coalesce" -> requireArguments(name, argumentCount, 1, Integer.MAX_VALUE);
            default -> throw new RSQLException(String.format("Function '%s' is not supported in memory", name));
        }
    }

    private static void requireArguments(String name, int count, int min, int max) {
        if (count < min || count > max) {
            throw new RSQLException(String.format("Function '%s' got %d argument(s)", name, count));
        }
    }

    static Object apply(String name, List<Object> arguments) {
        return switch (name) {
            case "upper" -> mapText(arguments.get(0), text -> text.toUpperCase(Locale.ROOT));
            case "lower" -> mapText(arguments.get(0), text -> text.toLowerCase(Locale.ROOT));
            case "concat" -> concat(arguments);
            case "coalesce" -> arguments.stream().filter(Objects::nonNull).findFirst().orElse(null);
            default -> throw new IllegalArgumentException("Unsupported function: " + name);
        };
    }

    /**
     * Cartesian product of argument values: every argument may reach several values.
     */
    static List<List<Object>> cartesian(List<List<Object>> columns) {
        List<List<Object>> tuples = new ArrayList<>();
        tuples.add(new ArrayList<>());
        for (List<Object> column : columns) {
            List<List<Object>> next = new ArrayList<>();
            for (List<Object> prefix : tuples) {
                for (Object value : column) {
                    List<Object> tuple = new ArrayList<>(prefix);
                    tuple.add(value);
                    next.add(tuple);
                }
            }
            tuples = next;
        }
        return tuples;
    }

    private static Object mapText(Object value, UnaryOperator<String> operation) {
        return value == null ? null : operation.apply(SortValues.textual(value));
    }

    /**
     * Same as the SQL {@code CONCAT} function (H2, PostgreSQL): {@code null} arguments are skipped.
     * Note: the SQL {@code ||} operator would return {@code null} instead.
     */
    private static Object concat(List<Object> arguments) {
        return arguments.stream()
                .filter(Objects::nonNull)
                .map(SortValues::textual)
                .collect(Collectors.joining());
    }
}
