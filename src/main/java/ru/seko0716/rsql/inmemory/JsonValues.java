package ru.seko0716.rsql.inmemory;

import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.JsonNode;

/**
 * Resolves dotted property paths on a Jackson tree.
 * <p>
 * Arrays are flattened, so {@code userRoles.role.code} yields the code of every role. A {@code null} entry in the
 * result stands for SQL NULL: a missing property, a JSON null, or an empty collection.
 */
final class JsonValues {

    private JsonValues() {
    }

    /**
     * @return Java values (String, BigDecimal, Boolean or JSON text for other nodes); {@code null} entries mean NULL
     */
    static List<Object> valuesOf(JsonNode root, String path) {
        List<JsonNode> nodes = new ArrayList<>();
        nodes.add(root);
        for (String segment : path.split("\\.")) {
            List<JsonNode> next = new ArrayList<>();
            for (JsonNode node : leaves(nodes)) {
                next.add(node != null && node.isObject() ? node.get(segment) : null);
            }
            nodes = next;
        }
        List<Object> values = new ArrayList<>();
        for (JsonNode leaf : leaves(nodes)) {
            values.add(toJavaValue(leaf));
        }
        return values;
    }

    private static List<JsonNode> leaves(List<JsonNode> nodes) {
        List<JsonNode> result = new ArrayList<>();
        for (JsonNode node : nodes) {
            if (node != null && node.isArray()) {
                if (node.isEmpty()) {
                    result.add(null);
                } else {
                    List<JsonNode> elements = new ArrayList<>();
                    for (JsonNode element : node) {
                        elements.add(element);
                    }
                    result.addAll(leaves(elements));
                }
            } else {
                result.add(node);
            }
        }
        return result;
    }

    private static Object toJavaValue(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isString()) {
            return node.asString();
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        if (node.isBoolean()) {
            return node.booleanValue();
        }
        return node.toString();
    }
}
