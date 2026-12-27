package tech.kayys.numou.reliability.adapter.postgres;

import tech.kayys.numou.event.spi.port.EventSerializerPort;
import tech.kayys.numou.reliability.outbox.OutboxEntry;
import tech.kayys.numou.reliability.spi.port.JdbcOutboxAppendPort;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

/**
 * PostgreSQL implementation of the shared JDBC outbox append bridge.
 *
 * <p>Only appends rows. It deliberately does not own transaction lifecycle or
 * delivery; the shared relay continues to use {@code OutboxStorePort}.
 */
public final class PostgresJdbcOutboxAppender implements JdbcOutboxAppendPort {
    private static final String INSERT = """
            INSERT INTO platform_outbox
                (entry_id, event_id, tenant_id, event_type, payload, created_at, available_at)
            VALUES (?, ?, ?, ?, CAST(? AS jsonb), ?, ?)
            ON CONFLICT (event_id) DO NOTHING
            """;

    private final EventSerializerPort serializer;

    public PostgresJdbcOutboxAppender(EventSerializerPort serializer) {
        this.serializer = Objects.requireNonNull(serializer, "serializer cannot be null");
    }

    @Override
    public void append(Connection connection, List<OutboxEntry> entries) throws SQLException {
        Objects.requireNonNull(connection, "connection cannot be null");
        Objects.requireNonNull(entries, "entries cannot be null");
        if (entries.isEmpty()) return;
        if (connection.getAutoCommit()) {
            throw new SQLException("A caller-owned transaction is required; auto-commit must be disabled");
        }

        try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
            for (OutboxEntry entry : entries) {
                Objects.requireNonNull(entry, "outbox entry cannot be null");
                var metadata = entry.envelope().metadata();
                statement.setObject(1, entry.entryId());
                statement.setObject(2, metadata.eventId().value());
                statement.setObject(3, metadata.tenantId());
                statement.setString(4, entry.envelope().eventType());
                statement.setString(5, serializer.serialize(entry.envelope()));
                statement.setObject(6, entry.createdAt().atOffset(ZoneOffset.UTC));
                statement.setObject(7, entry.availableAt().atOffset(ZoneOffset.UTC));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
}
