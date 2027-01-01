package tech.kayys.numou.reliability.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import tech.kayys.numou.reliability.spi.port.JdbcAggregateRevisionPort;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;

/** PostgreSQL compare-and-set adapter for tenant- and consumer-scoped aggregate revisions. */
@ApplicationScoped
public class JdbcAggregateRevisionAdapter implements JdbcAggregateRevisionPort {
    static final String ADVANCE = """
            INSERT INTO platform_inbox_aggregate_cursor
                (tenant_id, consumer_name, aggregate_type, aggregate_id, aggregate_revision)
            SELECT ?, ?, ?, ?, ?
             WHERE ? = 0
            ON CONFLICT (tenant_id, consumer_name, aggregate_type, aggregate_id)
            DO UPDATE SET aggregate_revision = EXCLUDED.aggregate_revision,
                          updated_at = clock_timestamp()
              WHERE platform_inbox_aggregate_cursor.aggregate_revision = ?
                AND EXCLUDED.aggregate_revision > platform_inbox_aggregate_cursor.aggregate_revision
            """;

    @Override
    public boolean advance(Connection connection, UUID tenantId, String consumerName,
                           String aggregateType, String aggregateId,
                           long expectedRevision, long newRevision) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(tenantId, "tenantId");
        requireText(consumerName, "consumerName");
        requireText(aggregateType, "aggregateType");
        requireText(aggregateId, "aggregateId");
        if (expectedRevision < 0 || newRevision <= expectedRevision) {
            throw new IllegalArgumentException("newRevision must be greater than a non-negative expectedRevision");
        }
        if (connection.isClosed()) throw new SQLException("caller-owned revision connection is closed");
        if (connection.getAutoCommit()) throw new SQLException("aggregate revision advance requires auto-commit=false");

        try (PreparedStatement statement = connection.prepareStatement(ADVANCE)) {
            statement.setObject(1, tenantId);
            statement.setString(2, consumerName);
            statement.setString(3, aggregateType);
            statement.setString(4, aggregateId);
            statement.setLong(5, newRevision);
            statement.setLong(6, expectedRevision);
            statement.setLong(7, expectedRevision);
            return statement.executeUpdate() == 1;
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " cannot be blank");
    }
}
