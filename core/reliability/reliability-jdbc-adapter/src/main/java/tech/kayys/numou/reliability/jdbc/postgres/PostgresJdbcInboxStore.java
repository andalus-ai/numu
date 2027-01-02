package tech.kayys.numou.reliability.jdbc.postgres;

import tech.kayys.numou.reliability.spi.port.JdbcInboxStorePort;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/**
 * PostgreSQL JDBC implementation of the shared consumer inbox.
 *
 * <p>This adapter never owns the connection lifecycle. Callers commit receipt
 * and lease acquisition before invoking a handler, then complete the receipt
 * on the same transaction as their local domain mutation.</p>
 */
public final class PostgresJdbcInboxStore implements JdbcInboxStorePort {
    static final String RECORD_ARRIVAL = """
            INSERT INTO platform_inbox
                (entry_id, consumer_name, event_id, event_type, received_at)
            VALUES (?, ?, ?, ?, clock_timestamp())
            ON CONFLICT (consumer_name, event_id) DO NOTHING
            """;
    static final String EVENT_TYPE = """
            SELECT event_type FROM platform_inbox
             WHERE consumer_name = ? AND event_id = ?
            """;
    static final String CLAIM = """
            UPDATE platform_inbox
               SET processing_token = ?,
                   locked_until = clock_timestamp() + (?::double precision * interval '1 millisecond')
             WHERE consumer_name = ? AND event_id = ? AND handled = false
               AND (locked_until IS NULL OR locked_until <= clock_timestamp())
            """;
    static final String RELEASE = """
            UPDATE platform_inbox
               SET processing_token = NULL, locked_until = NULL
             WHERE consumer_name = ? AND event_id = ?
               AND processing_token = ? AND handled = false
            """;
    static final String MARK_HANDLED = """
            UPDATE platform_inbox
               SET handled = true, processing_token = NULL, locked_until = NULL
             WHERE consumer_name = ? AND event_id = ?
               AND processing_token = ? AND handled = false
               AND locked_until > clock_timestamp()
            """;

    @Override
    public boolean recordArrival(Connection connection, String consumerName,
                                 String eventId, String eventType) throws SQLException {
        requireTransaction(connection);
        requireText(consumerName, "consumerName");
        requireText(eventId, "eventId");
        requireText(eventType, "eventType");
        try (PreparedStatement statement = connection.prepareStatement(RECORD_ARRIVAL)) {
            statement.setObject(1, UUID.randomUUID());
            statement.setString(2, consumerName);
            statement.setString(3, eventId);
            statement.setString(4, eventType);
            if (statement.executeUpdate() == 1) return true;
        }

        try (PreparedStatement statement = connection.prepareStatement(EVENT_TYPE)) {
            statement.setString(1, consumerName);
            statement.setString(2, eventId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Inbox receipt disappeared after duplicate insert");
                if (!eventType.equals(result.getString("event_type"))) {
                    throw new IllegalStateException("Event ID was reused with a different event type");
                }
            }
        }
        return false;
    }

    @Override
    public boolean claim(Connection connection, String consumerName, String eventId,
                         UUID claimToken, Duration leaseDuration) throws SQLException {
        requireTransaction(connection);
        requireText(consumerName, "consumerName");
        requireText(eventId, "eventId");
        Objects.requireNonNull(claimToken, "claimToken");
        Objects.requireNonNull(leaseDuration, "leaseDuration");
        long leaseMillis = leaseDuration.toMillis();
        if (leaseDuration.isZero() || leaseDuration.isNegative() || leaseMillis < 1) {
            throw new IllegalArgumentException("leaseDuration must be at least one millisecond");
        }
        try (PreparedStatement statement = connection.prepareStatement(CLAIM)) {
            statement.setObject(1, claimToken);
            statement.setLong(2, leaseMillis);
            statement.setString(3, consumerName);
            statement.setString(4, eventId);
            return statement.executeUpdate() == 1;
        }
    }

    @Override
    public boolean releaseClaim(Connection connection, String consumerName,
                                 String eventId, UUID claimToken) throws SQLException {
        requireTransaction(connection);
        requireText(consumerName, "consumerName");
        requireText(eventId, "eventId");
        Objects.requireNonNull(claimToken, "claimToken");
        try (PreparedStatement statement = connection.prepareStatement(RELEASE)) {
            statement.setString(1, consumerName);
            statement.setString(2, eventId);
            statement.setObject(3, claimToken);
            return statement.executeUpdate() == 1;
        }
    }

    @Override
    public boolean markHandled(Connection connection, String consumerName,
                               String eventId, UUID claimToken) throws SQLException {
        requireTransaction(connection);
        requireText(consumerName, "consumerName");
        requireText(eventId, "eventId");
        Objects.requireNonNull(claimToken, "claimToken");
        try (PreparedStatement statement = connection.prepareStatement(MARK_HANDLED)) {
            statement.setString(1, consumerName);
            statement.setString(2, eventId);
            statement.setObject(3, claimToken);
            return statement.executeUpdate() == 1;
        }
    }

    private static void requireTransaction(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        if (connection.isClosed()) throw new SQLException("caller-owned inbox connection is closed");
        if (connection.getAutoCommit()) {
            throw new SQLException("caller-owned inbox transaction requires auto-commit=false");
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
    }
}
