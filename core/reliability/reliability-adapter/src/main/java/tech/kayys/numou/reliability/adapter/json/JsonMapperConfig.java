package tech.kayys.numou.reliability.adapter.json;

import tools.jackson.core.StreamWriteFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.cfg.JsonNodeFeature;

/**
 * Applies the shared JSON compatibility policy for money-carrying payloads
 * (events, snapshots and API bodies) to the immutable Jackson 3 mapper builder.
 *
 * <ul>
 *   <li>Preserve BigDecimal scale in tree nodes.</li>
 *   <li>Write BigDecimal values in plain notation, never scientific notation.</li>
 *   <li>Ignore unknown properties so rolling deployments can read older snapshots.</li>
 * </ul>
 */
public final class JsonMapperConfig {

    private JsonMapperConfig() { }

    public static JsonMapper.Builder apply(JsonMapper.Builder builder) {
        return builder
                .enable(JsonNodeFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
                .configure(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN, true)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }
}
