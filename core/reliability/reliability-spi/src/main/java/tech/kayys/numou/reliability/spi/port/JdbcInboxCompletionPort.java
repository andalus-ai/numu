package tech.kayys.numou.reliability.spi.port;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Transaction-bound inbox completion for consumers that persist their domain
 * effect with JDBC.
 *
 * <p>The caller owns the connection and transaction. Implementations must not
 * commit, roll back, close the connection, or acquire another connection.
 * A successful completion must be committed in the same transaction as the
 * consumer's domain mutation.
 *
 * <p>Arrival recording and lease acquisition remain available through
 * {@link InboxStorePort}; this contract specifically closes the crash window
 * between committing a domain effect and marking its inbox event handled.
 */
public interface JdbcInboxCompletionPort {

    /**
     * Marks an event handled only when the supplied claim token is still the
     * current fencing token. Lease expiry alone does not invalidate a token:
     * a competing claimant must first replace it. The row update participates
     * in the caller's current transaction.
     *
     * @param connection caller-owned connection with auto-commit disabled
     * @param eventId tenant-qualified inbox event key
     * @param claimToken fencing token returned by the successful claim
     * @return true when this transaction changed the row; false when the event
     *         was already handled, missing, or the token was superseded
     */
    boolean markHandled(Connection connection, String eventId, UUID claimToken) throws SQLException;
}
