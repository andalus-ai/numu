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
import java.sql.Statement;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies domain writes and inbox completion share the caller's transaction. */
@Testcontainers(disabledWithoutDocker = true)
class JdbcInboxCompletionAdapterPostgresTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("numou_reliability")
            .withUsername("numou")
            .withPassword("numou");

    private final JdbcInboxCompletionAdapter adapter = new JdbcInboxCompletionAdapter();

    @BeforeEach
    void migrateAndPrepare() throws Exception {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .load().clean();
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load().migrate();
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE consumer_domain_effect (event_id text PRIMARY KEY)");
            statement.execute("INSERT INTO platform_inbox(entry_id,event_id,event_type,received_at,handled,processing_token,locked_until) "
                    + "VALUES ('" + UUID.randomUUID() + "', 'tenant-a:event-1', 'sample.created', '" + Instant.now()
                    + "', false, '" + CLAIM + "', now() + interval '5 minutes')");
        }
    }

    private static final UUID CLAIM = UUID.fromString("7e0f1d3a-5f8c-4e73-a0e2-3b5c7d9f1a20");

    @Test
    void domainEffectAndInboxCompletionCommitTogether() throws Exception {
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            insertDomainEffect(connection);
            assertThat(adapter.markHandled(connection, "tenant-a:event-1", CLAIM)).isTrue();
            connection.commit();
        }
        assertThat(domainEffectExists()).isTrue();
        assertThat(inboxHandled()).isTrue();
    }

    @Test
    void rollbackRevertsBothDomainEffectAndInboxCompletion() throws Exception {
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            insertDomainEffect(connection);
            assertThat(adapter.markHandled(connection, "tenant-a:event-1", CLAIM)).isTrue();
            connection.rollback();
        }
        assertThat(domainEffectExists()).isFalse();
        assertThat(inboxHandled()).isFalse();
    }

    @Test
    void supersededClaimCannotCompleteInbox() throws Exception {
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            insertDomainEffect(connection);
            assertThat(adapter.markHandled(connection, "tenant-a:event-1", UUID.randomUUID())).isFalse();
            connection.rollback();
        }
        assertThat(domainEffectExists()).isFalse();
        assertThat(inboxHandled()).isFalse();
    }

    @Test
    void requiresCallerManagedTransaction() throws Exception {
        try (Connection connection = connection()) {
            assertThatThrownBy(() -> adapter.markHandled(connection, "tenant-a:event-1", CLAIM))
                    .isInstanceOf(java.sql.SQLException.class)
                    .hasMessageContaining("auto-commit=false");
        }
    }

    private void insertDomainEffect(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO consumer_domain_effect(event_id) VALUES (?)")) {
            statement.setString(1, "tenant-a:event-1");
            statement.executeUpdate();
        }
    }

    private Connection connection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private boolean domainEffectExists() throws Exception {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT count(*) FROM consumer_domain_effect WHERE event_id = ?")) {
            statement.setString(1, "tenant-a:event-1");
            try (ResultSet rows = statement.executeQuery()) { rows.next(); return rows.getLong(1) == 1; }
        }
    }

    private boolean inboxHandled() throws Exception {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT handled FROM platform_inbox WHERE event_id = ?")) {
            statement.setString(1, "tenant-a:event-1");
            try (ResultSet rows = statement.executeQuery()) { rows.next(); return rows.getBoolean(1); }
        }
    }
}
