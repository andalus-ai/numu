package tech.kayys.numou.reliability.adapter.postgres;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class JdbcInboxConsumerScopePostgresTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("numou_reliability").withUsername("numou").withPassword("numou");

    private final JdbcInboxCompletionAdapter completion = new JdbcInboxCompletionAdapter();
    private final String eventId = "tenant-a:evt-shared";
    private final UUID consumerAClaim = UUID.randomUUID();
    private final UUID consumerBClaim = UUID.randomUUID();

    @BeforeEach
    void migrateAndSeed() throws Exception {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").cleanDisabled(false).load().clean();
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").load().migrate();
        try (Connection connection = connection(); PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO platform_inbox
                    (entry_id, consumer_name, event_id, event_type, received_at, processing_token, locked_until)
                VALUES (?, ?, ?, 'sample.created', clock_timestamp(), ?, clock_timestamp() + interval '5 minutes')
                """)) {
            insert.setObject(1, UUID.randomUUID());
            insert.setString(2, "consumer-a");
            insert.setString(3, eventId);
            insert.setObject(4, consumerAClaim);
            insert.executeUpdate();
            insert.setObject(1, UUID.randomUUID());
            insert.setString(2, "consumer-b");
            insert.setString(3, eventId);
            insert.setObject(4, consumerBClaim);
            insert.executeUpdate();
        }
    }

    @Test
    void sameEventHasIndependentReceiptAndCompletionPerConsumer() throws Exception {
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            assertThat(completion.markHandled(connection, "consumer-a", eventId, consumerAClaim)).isTrue();
            connection.commit();
        }
        assertThat(handled("consumer-a")).isTrue();
        assertThat(handled("consumer-b")).isFalse();
    }

    @Test
    void legacyDefaultConsumerReceiptRemainsUniqueAndAddressable() throws Exception {
        try (Connection connection = connection(); PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO platform_inbox(entry_id, event_id, event_type, received_at)
                VALUES (?, ?, 'legacy.event', clock_timestamp())
                """)) {
            insert.setObject(1, UUID.randomUUID());
            insert.setString(2, "tenant-a:legacy-event");
            insert.executeUpdate();
        }
        assertThat(consumerFor("tenant-a:legacy-event")).isEqualTo("default");
    }

    private boolean handled(String consumer) throws Exception {
        try (Connection connection = connection(); PreparedStatement query = connection.prepareStatement(
                "SELECT handled FROM platform_inbox WHERE consumer_name = ? AND event_id = ?")) {
            query.setString(1, consumer);
            query.setString(2, eventId);
            try (ResultSet rows = query.executeQuery()) { rows.next(); return rows.getBoolean(1); }
        }
    }

    private String consumerFor(String id) throws Exception {
        try (Connection connection = connection(); PreparedStatement query = connection.prepareStatement(
                "SELECT consumer_name FROM platform_inbox WHERE event_id = ?")) {
            query.setString(1, id);
            try (ResultSet rows = query.executeQuery()) { rows.next(); return rows.getString(1); }
        }
    }

    private Connection connection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
