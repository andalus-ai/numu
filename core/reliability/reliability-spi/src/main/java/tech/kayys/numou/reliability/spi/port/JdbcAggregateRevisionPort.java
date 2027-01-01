package tech.kayys.numou.reliability.spi.port;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Transaction-bound compare-and-set for a logical consumer's aggregate cursor.
 * The cursor is isolated by tenant, consumer, aggregate type and aggregate ID.
 */
public interface JdbcAggregateRevisionPort {
    /**
     * Advances a cursor only when its current revision equals expectedRevision
     * and newRevision is greater. For a new cursor, expectedRevision must be 0.
     *
     * <p>The operation participates in the caller's transaction. It does not
     * assume revisions are contiguous: event producers may increment aggregate
     * revisions for changes that do not emit integration events. Consumers that
     * require gap detection must apply their producer-specific sequence contract
     * before calling this method.
     *
     * @return true if the cursor advanced; false if another event already
     *         advanced it or the expected revision is stale
     */
    boolean advance(Connection connection, UUID tenantId, String consumerName,
                    String aggregateType, String aggregateId,
                    long expectedRevision, long newRevision) throws SQLException;
}
