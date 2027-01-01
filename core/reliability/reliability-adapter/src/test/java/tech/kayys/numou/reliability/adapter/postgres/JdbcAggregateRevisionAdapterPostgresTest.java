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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
class JdbcAggregateRevisionAdapterPostgresTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("numou_reliability").withUsername("numou").withPassword("numou");

    private final JdbcAggregateRevisionAdapter adapter = new JdbcAggregateRevisionAdapter();
    private UUID tenantId;

    @BeforeEach
    void migrate() {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").cleanDisabled(false).load().clean();
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").load().migrate();
        tenantId = UUID.randomUUID();
    }

    @Test
    void advancesOnlyFromExpectedRevisionAndScopesCursorByConsumerAndTenant() throws Exception {
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            assertThat(adapter.advance(connection, tenantId, "consumer-a", "venture", "v-1", 0, 1)).isTrue();
            connection.commit();
        }
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            assertThat(adapter.advance(connection, tenantId, "consumer-a", "venture", "v-1", 0, 2)).isFalse();
            assertThat(adapter.advance(connection, tenantId, "consumer-a", "venture", "v-1", 1, 3)).isTrue();
            assertThat(adapter.advance(connection, tenantId, "consumer-b", "venture", "v-1", 0, 1)).isTrue();
            assertThat(adapter.advance(connection, UUID.randomUUID(), "consumer-a", "venture", "v-1", 0, 1)).isTrue();
            connection.commit();
        }
        assertThat(revision(tenantId, "consumer-a", "venture", "v-1")).isEqualTo(3);
        assertThat(revision(tenantId, "consumer-b", "venture", "v-1")).isEqualTo(1);
    }

    @Test
    void cursorAdvanceRollsBackWithConsumerDomainEffect() throws Exception {
        try (Connection connection = connection(); PreparedStatement create = connection.prepareStatement(
                "CREATE TABLE consumer_effect (effect_id text PRIMARY KEY)")) {
            create.execute();
        }
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement effect = connection.prepareStatement("INSERT INTO consumer_effect VALUES (?)")) {
                effect.setString(1, "effect-1");
                effect.executeUpdate();
            }
            assertThat(adapter.advance(connection, tenantId, "consumer-a", "venture", "v-2", 0, 1)).isTrue();
            connection.rollback();
        }
        assertThat(revision(tenantId, "consumer-a", "venture", "v-2")).isZero();
        try (Connection connection = connection(); PreparedStatement query = connection.prepareStatement(
                "SELECT count(*) FROM consumer_effect WHERE effect_id = ?")) {
            query.setString(1, "effect-1");
            try (ResultSet rows = query.executeQuery()) { rows.next(); assertThat(rows.getLong(1)).isZero(); }
        }
    }

    @Test
    void rejectsInvalidRevisionTransitionsAndAutoCommit() throws Exception {
        try (Connection connection = connection()) {
            assertThatThrownBy(() -> adapter.advance(connection, tenantId, "consumer-a", "venture", "v-3", 0, 1))
                    .isInstanceOf(java.sql.SQLException.class).hasMessageContaining("auto-commit=false");
            connection.setAutoCommit(false);
            assertThatThrownBy(() -> adapter.advance(connection, tenantId, "consumer-a", "venture", "v-3", 1, 1))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    private Connection connection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private long revision(UUID tenant, String consumer, String type, String id) throws Exception {
        try (Connection connection = connection(); PreparedStatement query = connection.prepareStatement("""
                SELECT aggregate_revision FROM platform_inbox_aggregate_cursor
                 WHERE tenant_id = ? AND consumer_name = ? AND aggregate_type = ? AND aggregate_id = ?
                """)) {
            query.setObject(1, tenant);
            query.setString(2, consumer);
            query.setString(3, type);
            query.setString(4, id);
            try (ResultSet rows = query.executeQuery()) { return rows.next() ? rows.getLong(1) : 0; }
        }
    }
}
