package tech.kayys.numou.reliability.adapter.json;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class JsonMapperConfigTest {

    private final JsonMapper mapper = JsonMapperConfig.apply(JsonMapper.builder()).build();

    @Test
    void preservesBigDecimalScaleInTreeNodes() throws Exception {
        var tree = mapper.readTree("{\"amount\":28000.00}");

        assertEquals(2, tree.get("amount").decimalValue().scale());
    }

    @Test
    void writesBigDecimalWithoutScientificNotation() throws Exception {
        assertEquals("{\"amount\":28000.00}",
                mapper.writeValueAsString(new MoneyPayload(new BigDecimal("28000.00"))));
    }

    @Test
    void ignoresUnknownSnapshotPropertiesForRollingDeployments() throws Exception {
        var payload = mapper.readValue(
                "{\"amount\":28000.00,\"introducedByNewerNode\":true}",
                MoneyPayload.class);

        assertEquals(new BigDecimal("28000.00"), payload.amount());
    }

    record MoneyPayload(BigDecimal amount) { }
}
