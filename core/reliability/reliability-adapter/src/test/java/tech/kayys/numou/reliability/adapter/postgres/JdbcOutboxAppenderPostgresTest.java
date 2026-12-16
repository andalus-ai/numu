package tech.kayys.numou.reliability.adapter.postgres;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.identifier.EventId;
import tech.kayys.numou.event.domain.valueobject.EventMetadata;
import tech.kayys.numou.reliability.adapter.json.EventTypeRegistry;
import tech.kayys.numou.reliability.adapter.json.JsonDomainEvent;
import tech.kayys.numou.reliability.adapter.json.JsonEventSerializer;
import tech.kayys.numou.reliability.adapter.json.JsonMapperConfig;
import tech.kayys.numou.reliability.outbox.OutboxEntry;
import tools.jackson.databind.json.JsonMapper;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Proves the JDBC append participates in, and never owns, the caller's transaction. */
@Testcontainers(disabledWithoutDocker = true)
class JdbcOutboxAppenderPostgresTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("numou_reliability")
            .withUsername("numou")
            .withPassword("numou");

    private JdbcOutboxAppender appender;

    @BeforeEach
    void migrateAndConfigure() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .load().clean();
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load().migrate();

        var mapper = JsonMapperConfig.apply(JsonMapper.builder()).build();
        var registry = new EventTypeRegistry().registerFallback(JsonDomainEvent.class);
        appender = new JdbcOutboxAppender(new JsonEventSerializer(mapper, registry));
    }

    @Test
    void appendIsVisibleOnlyAfterCallerCommits() throws Exception {
        OutboxEntry entry = entry();
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            appender.append(connection, java.util.List.of(entry));
            assertThat(count(entry.envelope().metadata().eventId().value())).isZero();
            connection.commit();
        }
        assertThat(count(entry.envelope().metadata().eventId().value())).isEqualTo(1);
    }

    @Test
    void callerRollbackRemovesAppendedOutboxEntry() throws Exception {
        OutboxEntry entry = entry();
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            appender.append(connection, java.util.List.of(entry));
            connection.rollback();
        }
        assertThat(count(entry.envelope().metadata().eventId().value())).isZero();
    }

    @Test
    void emptyAppendDoesNotChangeCallerTransaction() throws Exception {
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            appender.append(connection, java.util.List.of());
            assertThat(connection.getAutoCommit()).isFalse();
            connection.rollback();
        }
    }

    private OutboxEntry entry() {
        Instant now = Instant.now();
        UUID tenantId = UUID.randomUUID();
        var payload = new JsonDomainEvent(UUID.randomUUID(), now.toString(),
                "notification.created", JsonMapper.builder().build().createObjectNode().put("id", UUID.randomUUID().toString()));
        var metadata = new EventMetadata(EventId.generate(), null, null, tenantId, null,
                "notification-service", now.toString(), null);
        return new OutboxEntry(UUID.randomUUID(), EventEnvelope.of(metadata, payload), now, now, 0, false);
    }

    private Connection connection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private long count(UUID eventId) throws Exception {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT count(*) FROM platform_outbox WHERE event_id = ?")) {
            statement.setObject(1, eventId);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getLong(1);
            }
        }
    }
}