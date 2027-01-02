package tech.kayys.numou.reliability.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import tech.kayys.numou.reliability.spi.port.JdbcInboxCompletionPort;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;

/** PostgreSQL transaction-bound, consumer-scoped inbox completion. */
@ApplicationScoped
public class JdbcInboxCompletionAdapter implements JdbcInboxCompletionPort {
    static final String MARK_HANDLED = """
            UPDATE platform_inbox
               SET handled = true, processing_token = NULL, locked_until = NULL
             WHERE consumer_name = ? AND event_id = ? AND processing_token = ? AND handled = false
               AND locked_until > clock_timestamp()
            """;

    @Override
    public boolean markHandled(Connection connection, String consumerName, String eventId, UUID claimToken) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        if (consumerName == null || consumerName.isBlank()) throw new IllegalArgumentException("consumerName cannot be blank");
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(claimToken, "claimToken");
        if (connection.isClosed()) throw new SQLException("caller-owned inbox connection is closed");
        if (connection.getAutoCommit()) throw new SQLException("transaction-bound inbox completion requires auto-commit=false");

        try (PreparedStatement statement = connection.prepareStatement(MARK_HANDLED)) {
            statement.setString(1, consumerName);
            statement.setString(2, eventId);
            statement.setObject(3, claimToken);
            return statement.executeUpdate() == 1;
        }
    }
}
