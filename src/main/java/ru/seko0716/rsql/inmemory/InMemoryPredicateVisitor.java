package ru.seko0716.rsql.inmemory;

import java.util.List;
import java.util.Map;

import cz.jirutka.rsql.parser.ast.AndNode;
import cz.jirutka.rsql.parser.ast.ComparisonNode;
import cz.jirutka.rsql.parser.ast.OrNode;
import cz.jirutka.rsql.parser.ast.RSQLVisitor;
import io.github.perplexhub.rsql.PathUtils;
import tools.jackson.databind.JsonNode;

/**
 * Walks the RSQL AST and evaluates every comparison against a Jackson tree.
 * <p>
 * A comparison matches if at least one value reached by its selector matches (collections are "any element").
 */
final class InMemoryPredicateVisitor implements RSQLVisitor<Boolean, JsonNode> {

    private final ValueMatcher valueMatcher;
    private final Map<String, String> propertyPathMapper;

    InMemoryPredicateVisitor(ValueMatcher valueMatcher, Map<String, String> propertyPathMapper) {
        this.valueMatcher = valueMatcher;
        this.propertyPathMapper = propertyPathMapper;
    }

    @Override
    public Boolean visit(AndNode node, JsonNode root) {
        return node.getChildren().stream().allMatch(child -> child.accept(this, root));
    }

    @Override
    public Boolean visit(OrNode node, JsonNode root) {
        return node.getChildren().stream().anyMatch(child -> child.accept(this, root));
    }

    @Override
    public Boolean visit(ComparisonNode node, JsonNode root) {
        String path = PathUtils.expectBestMapping(node.getSelector(), propertyPathMapper);
        List<String> arguments = node.getArguments();
        return JsonValues.valuesOf(root, path).stream()
                .anyMatch(value -> valueMatcher.matches(node.getOperator(), value, arguments));
    }
}
