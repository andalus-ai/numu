package tech.kayys.numou.reliability.spi.port;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Transaction-bound inbox completion for consumers that persist their domain
 * effect with JDBC. The caller owns the connection and transaction.
 */
public interface JdbcInboxCompletionPort {
    /**
     * Compatibility entry point for the default logical consumer.
     */
    default boolean markHandled(Connection connection, String eventId, UUID claimToken) throws SQLException {
        return markHandled(connection, InboxStorePort.DEFAULT_CONSUMER, eventId, claimToken);
    }

    /**
     * Marks a consumer-specific receipt handled using the caller's active
     * transaction. Implementations must not manage the connection lifecycle.
     */
    boolean markHandled(Connection connection, String consumerName, String eventId, UUID claimToken) throws SQLException;
}
