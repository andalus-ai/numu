package tech.kayys.numou.aggregate.persistence;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PgDocumentRepositoryTest {

    private final ObjectMapper mapper = JsonMapper.builder().build();

    record Snapshot(String value) { }

    @Test
    void decodesCanonicalJsonObject() throws Exception {
        Snapshot snapshot = PgDocumentRepository.decodeSnapshot("{\"value\":\"wallet\"}", Snapshot.class, mapper);

        assertEquals("wallet", snapshot.value());
    }

    @Test
    void decodesLegacyJsonStringContainingObject() throws Exception {
        Snapshot snapshot = PgDocumentRepository.decodeSnapshot(
                "\"{\\\"value\\\":\\\"wallet\\\"}\"", Snapshot.class, mapper);

        assertEquals("wallet", snapshot.value());
    }

    @Test
    void rejectsNonObjectDocument() {
        assertThrows(IllegalStateException.class,
                () -> PgDocumentRepository.decodeSnapshot("[1,2,3]", Snapshot.class, mapper));
    }
}
