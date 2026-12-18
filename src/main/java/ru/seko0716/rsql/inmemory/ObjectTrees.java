package ru.seko0716.rsql.inmemory;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Conversion of arbitrary objects into Jackson 3 trees shared by filtering and sorting.
 */
final class ObjectTrees {

    static final JsonMapper DEFAULT_MAPPER = withIsoDates(JsonMapper.builder().build());

    private ObjectTrees() {
    }

    /**
     * Dates must reach the tree as ISO text (see {@link TemporalValues}), whatever the caller's mapper is configured with.
     */
    static JsonMapper withIsoDates(JsonMapper mapper) {
        return mapper.rebuild()
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS,
                        DateTimeFeature.WRITE_DATE_KEYS_AS_TIMESTAMPS,
                        DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS)
                .build();
    }

    static JsonNode toTree(Object input, JsonMapper mapper) {
        if (input == null) {
            return null;
        }
        if (input instanceof JsonNode node) {
            return node;
        }
        return mapper.valueToTree(input);
    }
}
