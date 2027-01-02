package tech.kayys.numou.reliability.spi.port;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;

/**
 * Caller-transaction-bound JDBC operations for the shared consumer inbox.
 *
 * <p>Receipt creation and lease acquisition are normally committed in a short
 * transaction before invoking a handler. Domain mutation and {@link
 * #markHandled(Connection, String, String, UUID)} must share one later
 * transaction. The caller owns every connection and transaction.</p>
 *
 * <p>Event IDs must be tenant-qualified by the trusted consumer boundary until
 * the shared inbox schema has a first-class tenant column.</p>
 */
public interface JdbcInboxStorePort {
    /** Records the first arrival for this logical consumer/event pair. */
    boolean recordArrival(Connection connection, String consumerName,
                          String eventId, String eventType) throws SQLException;

    /**
     * Acquires a database-clock lease for an unhandled receipt.
     * Returns false when the receipt is absent, already handled, or leased.
     */
    boolean claim(Connection connection, String consumerName, String eventId,
                  UUID claimToken, Duration leaseDuration) throws SQLException;

    /** Releases only the lease owned by the supplied token. */
    boolean releaseClaim(Connection connection, String consumerName,
                         String eventId, UUID claimToken) throws SQLException;

    /**
     * Completes only a live lease owned by the supplied token. Call this on the
     * same transaction/connection as the consumer's local domain mutation.
     */
    boolean markHandled(Connection connection, String consumerName,
                        String eventId, UUID claimToken) throws SQLException;
}
