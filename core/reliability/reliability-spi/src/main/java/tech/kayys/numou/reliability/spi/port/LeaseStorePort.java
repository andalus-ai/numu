package tech.kayys.numou.reliability.spi.port;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.reliability.lease.LeaseFence;
import tech.kayys.numou.reliability.lease.LeaseGrant;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Atomic durable lease contract for coordinating work across processes.
 *
 * <p>The backend allocates a strictly increasing fencing token per scope.
 * Every protected resource write must validate that token atomically against
 * the resource's accepted generation; possession of a lease alone does not
 * fence a stale writer. Scope keys must be canonical and tenant-qualified by
 * the caller using trusted execution context. This port is not an
 * authorization boundary.
 */
public interface LeaseStorePort {

    /** Acquires an absent or expired scope, returning empty on contention. */
    Uni<Optional<LeaseGrant>> tryAcquire(String scopeKey, UUID ownerId, UUID leaseId, Duration ttl);

    /** Renews only the exact, currently unexpired owner generation. */
    Uni<Optional<LeaseGrant>> renew(LeaseFence fence, Duration ttl);

    /** Expires only the exact owner generation; stale owners cannot release successors. */
    Uni<Boolean> release(LeaseFence fence);
}
