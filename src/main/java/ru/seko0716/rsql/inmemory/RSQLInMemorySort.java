package ru.seko0716.rsql.inmemory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * In-memory counterpart of {@code RSQLJPASupport.toSort}, with the same sort syntax:
 * {@code "field1,asc;field2,desc;field3.subfield,asc,ic"}.
 * <ul>
 *     <li>{@code ;} separates sort keys, {@code ,} separates the key, the direction and {@code ic};</li>
 *     <li>direction {@code asc} sorts ascending, any other value descending; the default is ascending;</li>
 *     <li>{@code ic} compares strings ignoring case;</li>
 *     <li>nested paths, {@code propertyPathMapper}, and functions {@code @upper[..]}, {@code @lower[..]},
 *     {@code @concat[..|..]}, {@code @coalesce[..|..]} with static values {@code #..} are supported;
 *     functions are checked against the whitelist and blacklist (regular expressions) at build time.</li>
 * </ul>
 * Differences from SQL: {@code null} is the lowest value (first when ascending, last when descending);
 * for a collection the smallest value is used when ascending and the largest when descending.
 * <p>
 * Instances are immutable and thread-safe.
 */
public final class RSQLInMemorySort {

    private final List<Term> terms;
    private final Map<String, String> propertyPathMapper;
    private final JsonMapper objectMapper;

    private RSQLInMemorySort(Builder builder) {
        this.propertyPathMapper = builder.propertyPathMapper != null ? builder.propertyPathMapper : Map.of();
        this.objectMapper = builder.objectMapper != null
                ? ObjectTrees.withIsoDates(builder.objectMapper)
                : ObjectTrees.DEFAULT_MAPPER;
        this.terms = parseTerms(builder.sortQuery, builder.procedureWhiteList, builder.procedureBlackList);
    }

    /**
     * @param sortQuery sort query; {@code null} or blank keeps the original order
     * @throws RuntimeException if a function is not whitelisted, is blacklisted or is not supported in memory
     */
    public static RSQLInMemorySort of(String sortQuery) {
        return builder().sortQuery(sortQuery).build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return a new sorted list; the input collection is not modified
     */
    public <T> List<T> sort(Collection<T> items) {
        if (terms.isEmpty()) {
            return new ArrayList<>(items);
        }
        List<Keyed<T>> keyed = items.stream()
                .map(item -> new Keyed<>(item, keysOf(item)))
                .toList();
        return keyed.stream()
                .sorted((left, right) -> compare(left.keys(), right.keys()))
                .map(Keyed::item)
                .collect(Collectors.toList());
    }

    private <T> List<Object> keysOf(T item) {
        JsonNode tree = ObjectTrees.toTree(item, objectMapper);
        List<Object> keys = new ArrayList<>(terms.size());
        for (Term term : terms) {
            List<Object> values = term.expression().values(tree, propertyPathMapper);
            keys.add(SortValues.representative(values, term.ascending(), term.ignoreCase()));
        }
        return keys;
    }

    private int compare(List<Object> left, List<Object> right) {
        for (int i = 0; i < terms.size(); i++) {
            Term term = terms.get(i);
            int result = SortValues.compare(left.get(i), right.get(i), term.ignoreCase());
            if (result != 0) {
                return term.ascending() ? result : -result;
            }
        }
        return 0;
    }

    private static List<Term> parseTerms(String sortQuery, Collection<String> whiteList, Collection<String> blackList) {
        if (sortQuery == null || sortQuery.isBlank()) {
            return List.of();
        }
        List<Term> terms = new ArrayList<>();
        for (String sort : sortQuery.split(";")) {
            String[] parts = Stream.of(sort.split(","))
                    .filter(part -> !part.isBlank())
                    .toArray(String[]::new);
            if (parts.length == 0) {
                continue;
            }
            SortExpression expression = SortExpression.parse(parts[0]);
            SortExpression.assertWhiteListed(expression, whiteList);
            SortExpression.assertNotBlackListed(expression, blackList);
            SortExpression.assertSupported(expression);
            boolean ascending = parts.length < 2 || "asc".equalsIgnoreCase(parts[1]);
            boolean ignoreCase = parts.length > 2 && "ic".equalsIgnoreCase(parts[2]);
            terms.add(new Term(expression, ascending, ignoreCase));
        }
        return terms;
    }

    private record Term(SortExpression expression, boolean ascending, boolean ignoreCase) {
    }

    private record Keyed<T>(T item, List<Object> keys) {
    }

    public static final class Builder {

        private String sortQuery;
        private Map<String, String> propertyPathMapper;
        private Collection<String> procedureWhiteList;
        private Collection<String> procedureBlackList;
        private JsonMapper objectMapper;

        private Builder() {
        }

        public Builder sortQuery(String sortQuery) {
            this.sortQuery = sortQuery;
            return this;
        }

        /**
         * @param propertyPathMapper alias -> property path, as for filters
         */
        public Builder propertyPathMapper(Map<String, String> propertyPathMapper) {
            this.propertyPathMapper = propertyPathMapper;
            return this;
        }

        /**
         * @param procedureWhiteList function names (regular expressions) allowed in sort keys; {@code null} allows none
         */
        public Builder procedureWhiteList(Collection<String> procedureWhiteList) {
            this.procedureWhiteList = procedureWhiteList;
            return this;
        }

        /**
         * @param procedureBlackList function names (regular expressions) forbidden in sort keys
         */
        public Builder procedureBlackList(Collection<String> procedureBlackList) {
            this.procedureBlackList = procedureBlackList;
            return this;
        }

        /**
         * @param objectMapper Jackson 3 mapper used to convert input objects to trees
         */
        public Builder objectMapper(JsonMapper objectMapper) {
            this.objectMapper = objectMapper;
            return this;
        }

        public RSQLInMemorySort build() {
            return new RSQLInMemorySort(this);
        }
    }
}
