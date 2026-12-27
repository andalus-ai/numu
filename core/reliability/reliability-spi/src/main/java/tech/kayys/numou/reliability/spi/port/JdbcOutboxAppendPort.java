package tech.kayys.numou.reliability.spi.port;

import tech.kayys.numou.reliability.outbox.OutboxEntry;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Optional JDBC transaction bridge for the canonical platform outbox.
 *
 * <p>The caller must supply a connection with auto-commit disabled and owns the transaction.
 * Implementations must
 * neither commit, roll back, close, nor change auto-commit on that connection.
 * This allows a capability to persist its own state and append the corresponding
 * platform event in the same database transaction.
 */
public interface JdbcOutboxAppendPort {
    /**
     * Appends entries using the supplied transaction. The operation is idempotent
     * by the event ID enforced by the shared platform outbox schema.
     *
     * @param connection active caller-owned JDBC connection
     * @param entries entries to append; an empty list is a no-op
     * @throws SQLException if the insert fails; the caller decides transaction rollback
     */
    void append(Connection connection, List<OutboxEntry> entries) throws SQLException;
}