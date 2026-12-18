package ru.seko0716.rsql.inmemory;

import java.util.Map;
import java.util.function.Predicate;

import cz.jirutka.rsql.parser.RSQLParser;
import cz.jirutka.rsql.parser.ast.Node;
import io.github.perplexhub.rsql.RSQLOperators;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * In-memory counterpart of {@code RSQLJPASupport.toSpecification}: accepts the same RSQL string and answers
 * whether a given object matches it.
 * <p>
 * Any object is converted to a Jackson 3 tree first, so nested fields, collections and records/beans are supported.
 * Missing properties and {@code null} values behave like SQL {@code NULL}. Collections match when any element matches.
 * <p>
 * Instances are immutable and thread-safe.
 */
public final class RSQLInMemoryFilter implements Predicate<Object> {

    private final Node rootNode;
    private final JsonMapper objectMapper;
    private final InMemoryPredicateVisitor visitor;

    private RSQLInMemoryFilter(Builder builder) {
        this.rootNode = hasText(builder.rsql)
                ? new RSQLParser(RSQLOperators.supportedOperators()).parse(builder.rsql)
                : null;
        this.objectMapper = builder.objectMapper != null
                ? ObjectTrees.withIsoDates(builder.objectMapper)
                : ObjectTrees.DEFAULT_MAPPER;
        this.visitor = new InMemoryPredicateVisitor(
                new ValueMatcher(builder.strictEquality, builder.likeEscapeCharacter),
                builder.propertyPathMapper != null ? builder.propertyPathMapper : Map.of());
    }

    /**
     * Creates a filter with default settings.
     *
     * @param rsql RSQL query; {@code null} or blank matches every object
     * @return the filter
     * @throws cz.jirutka.rsql.parser.RSQLParserException if the query is malformed
     */
    public static RSQLInMemoryFilter of(String rsql) {
        return builder().rsql(rsql).build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * @param input any object (bean, record, map, Jackson {@link JsonNode}, ...); may be {@code null}
     * @return {@code true} if the object matches the RSQL query
     */
    @Override
    public boolean test(Object input) {
        if (rootNode == null) {
            return true;
        }
        return Boolean.TRUE.equals(rootNode.accept(visitor, ObjectTrees.toTree(input, objectMapper)));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public static final class Builder {

        private String rsql;
        private boolean strictEquality;
        private Character likeEscapeCharacter;
        private Map<String, String> propertyPathMapper;
        private JsonMapper objectMapper;

        private Builder() {
        }

        public Builder rsql(String rsql) {
            this.rsql = rsql;
            return this;
        }

        /**
         * @param strictEquality if {@code true}, {@code ==} on strings is an exact match (no {@code *} / {@code ^} handling)
         */
        public Builder strictEquality(boolean strictEquality) {
            this.strictEquality = strictEquality;
            return this;
        }

        /**
         * @param likeEscapeCharacter escape character for LIKE patterns, e.g. {@code '$'}
         */
        public Builder likeEscapeCharacter(Character likeEscapeCharacter) {
            this.likeEscapeCharacter = likeEscapeCharacter;
            return this;
        }

        /**
         * @param propertyPathMapper alias -> property path, applied to selectors like in {@code RSQLJPASupport}
         */
        public Builder propertyPathMapper(Map<String, String> propertyPathMapper) {
            this.propertyPathMapper = propertyPathMapper;
            return this;
        }

        /**
         * @param objectMapper Jackson 3 mapper used to convert input objects to trees (custom naming, modules, ...)
         */
        public Builder objectMapper(JsonMapper objectMapper) {
            this.objectMapper = objectMapper;
            return this;
        }

        public RSQLInMemoryFilter build() {
            return new RSQLInMemoryFilter(this);
        }
    }
}
