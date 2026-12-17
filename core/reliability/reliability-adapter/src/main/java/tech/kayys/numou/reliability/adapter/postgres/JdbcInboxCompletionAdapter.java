package tech.kayys.numou.reliability.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import tech.kayys.numou.reliability.spi.port.JdbcInboxCompletionPort;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;

/**
 * PostgreSQL implementation of transaction-bound inbox completion.
 *
 * <p>It deliberately does not manage connection lifecycle or transaction
 * boundaries. Consumers can therefore update their own tables and complete
 * the inbox row atomically on one connection.
 */
@ApplicationScoped
public class JdbcInboxCompletionAdapter implements JdbcInboxCompletionPort {

    static final String MARK_HANDLED = """
            UPDATE platform_inbox
               SET handled = true, processing_token = NULL, locked_until = NULL
             WHERE event_id = ? AND processing_token = ? AND handled = false
            """;

    @Override
    public boolean markHandled(Connection connection, String eventId, UUID claimToken) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(claimToken, "claimToken");
        if (connection.isClosed()) {
            throw new SQLException("caller-owned inbox connection is closed");
        }
        if (connection.getAutoCommit()) {
            throw new SQLException("transaction-bound inbox completion requires auto-commit=false");
        }

        try (PreparedStatement statement = connection.prepareStatement(MARK_HANDLED)) {
            statement.setString(1, eventId);
            statement.setObject(2, claimToken);
            return statement.executeUpdate() == 1;
        }
    }
}
