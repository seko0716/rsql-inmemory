package ru.seko0716.rsql.inmemory;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import io.github.perplexhub.rsql.FunctionBlackListedException;
import io.github.perplexhub.rsql.FunctionNotWhiteListedException;
import io.github.perplexhub.rsql.PathUtils;
import tools.jackson.databind.JsonNode;

/**
 * A sort key of rsql-jpa-specification: a property path, a function call ({@code @upper[code]}) or a static value ({@code #123}).
 * Parsing, whitelist and blacklist checks follow {@code Selector} from rsql-jpa.
 */
sealed interface SortExpression {

    Pattern LONG_PATTERN = Pattern.compile("-?\\d+");
    Pattern DOUBLE_PATTERN = Pattern.compile("-?\\d+(\\.\\d+)?");

    record Path(String path) implements SortExpression {
    }

    record Literal(Object value) implements SortExpression {
    }

    record Call(String function, List<SortExpression> arguments) implements SortExpression {
    }

    static SortExpression parse(String column) {
        if (column.startsWith("@")) {
            int argStart = column.indexOf('[');
            int argEnd = column.lastIndexOf(']');
            if (argStart > 0 && argEnd > argStart) {
                List<SortExpression> arguments = Stream.of(column.substring(argStart + 1, argEnd).split("\\|"))
                        .map(String::trim)
                        .map(SortExpression::parse)
                        .toList();
                return new Call(column.substring(1, argStart), arguments);
            }
        } else if (column.startsWith("#")) {
            return new Literal(literal(column.substring(1)));
        }
        return new Path(column);
    }

    private static Object literal(String value) {
        if (Objects.equals(value, "null")) {
            return null;
        }
        if (LONG_PATTERN.matcher(value).matches()) {
            return Long.parseLong(value);
        }
        if (DOUBLE_PATTERN.matcher(value).matches()) {
            return Double.parseDouble(value);
        }
        if ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value)) {
            return Boolean.valueOf(value);
        }
        return value.replace('\t', ' ');
    }

    /**
     * Values reached by this expression. A path can reach several values (collections), a function applied
     * to such arguments produces one value per combination of them.
     */
    default List<Object> values(JsonNode tree, Map<String, String> propertyPathMapper) {
        if (this instanceof Path path) {
            return JsonValues.valuesOf(tree, PathUtils.expectBestMapping(path.path(), propertyPathMapper));
        }
        if (this instanceof Literal literal) {
            return Collections.singletonList(literal.value());
        }
        Call call = (Call) this;
        List<List<Object>> columns = call.arguments().stream()
                .map(argument -> argument.values(tree, propertyPathMapper))
                .toList();
        return SortFunctions.cartesian(columns).stream()
                .map(arguments -> (Object) SortFunctions.apply(call.function(), arguments))
                .toList();
    }

    static void assertWhiteListed(SortExpression expression, Collection<String> whiteList) {
        if (expression instanceof Call call) {
            if (whiteList == null || !matchesAny(call.function(), whiteList)) {
                throw new FunctionNotWhiteListedException(call.function());
            }
            call.arguments().forEach(argument -> assertWhiteListed(argument, whiteList));
        }
    }

    static void assertNotBlackListed(SortExpression expression, Collection<String> blackList) {
        if (blackList == null || blackList.isEmpty()) {
            return;
        }
        if (expression instanceof Call call) {
            if (matchesAny(call.function(), blackList)) {
                throw new FunctionBlackListedException(call.function());
            }
            call.arguments().forEach(argument -> assertNotBlackListed(argument, blackList));
        }
    }

    static void assertSupported(SortExpression expression) {
        if (expression instanceof Call call) {
            SortFunctions.assertSupported(call.function(), call.arguments().size());
            call.arguments().forEach(SortExpression::assertSupported);
        }
    }

    /**
     * Function names in whitelist/blacklist are regular expressions matched against the whole name.
     */
    private static boolean matchesAny(String value, Collection<String> patterns) {
        return patterns.stream().anyMatch(value::matches);
    }
}
