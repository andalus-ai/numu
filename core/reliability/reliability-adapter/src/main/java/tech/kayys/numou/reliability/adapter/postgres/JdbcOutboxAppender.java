package tech.kayys.numou.reliability.adapter.postgres;

import tech.kayys.numou.reliability.adapter.json.JsonEventSerializer;
import tech.kayys.numou.reliability.outbox.OutboxEntry;
import tech.kayys.numou.reliability.spi.port.JdbcOutboxAppendPort;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;

/**
 * JDBC append implementation for callers that must include the canonical
 * platform outbox row in their own PostgreSQL transaction.
 *
 * <p>This is deliberately separate from {@link PgOutboxStore}: the existing
 * reactive store remains responsible for reactive append/claim/relay operations.
 * This adapter only appends through a caller-owned JDBC connection; it never
 * manages the connection lifecycle or transaction boundary.
 */
public final class JdbcOutboxAppender implements JdbcOutboxAppendPort {
    static final String INSERT = """
            INSERT INTO platform_outbox
                (entry_id, event_id, tenant_id, event_type, payload, created_at, available_at)
            VALUES (?, ?, ?, ?, CAST(? AS jsonb), ?, ?)
            ON CONFLICT (event_id) DO NOTHING
            """;

    private final JsonEventSerializer serializer;

    public JdbcOutboxAppender(JsonEventSerializer serializer) {
        this.serializer = Objects.requireNonNull(serializer, "serializer is required");
    }

    @Override
    public void append(Connection connection, List<OutboxEntry> entries) throws SQLException {
        Objects.requireNonNull(connection, "connection is required");
        Objects.requireNonNull(entries, "entries are required");
        if (entries.isEmpty()) return;

        try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
            for (OutboxEntry entry : entries) {
                Objects.requireNonNull(entry, "outbox entry is required");
                var metadata = entry.envelope().metadata();
                statement.setObject(1, entry.entryId());
                statement.setObject(2, metadata.eventId().value());
                statement.setObject(3, metadata.tenantId());
                statement.setString(4, entry.envelope().eventType());
                statement.setString(5, serializer.serialize(entry.envelope()));
                statement.setTimestamp(6, Timestamp.from(entry.createdAt()));
                statement.setTimestamp(7, Timestamp.from(entry.availableAt()));
                statement.executeUpdate();
            }
        }
    }
}