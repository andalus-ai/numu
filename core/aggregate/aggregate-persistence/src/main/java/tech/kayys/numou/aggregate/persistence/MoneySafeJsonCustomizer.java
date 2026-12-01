package tech.kayys.numou.aggregate.persistence;

import io.quarkus.jackson.JsonMapperBuilderCustomizer;
import jakarta.inject.Singleton;
import tech.kayys.numou.reliability.adapter.json.JsonMapperConfig;
import tools.jackson.databind.json.JsonMapper;

/** Applies the shared money-safe JSON policy to Quarkus' immutable Jackson 3 mapper. */
@Singleton
public class MoneySafeJsonCustomizer implements JsonMapperBuilderCustomizer {

    @Override
    public void customize(JsonMapper.Builder builder) {
        JsonMapperConfig.apply(builder);
    }
}
