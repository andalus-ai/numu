package tech.kayys.numou.reliability.lease;

import java.util.Objects;
import java.util.UUID;

/** Immutable fencing identity for one owner generation of a durable scope lease. */
public record LeaseFence(String scopeKey, UUID ownerId, UUID leaseId, long fencingToken) {
    public LeaseFence {
        if (scopeKey == null || scopeKey.isBlank() || scopeKey.length() > 512) {
            throw new IllegalArgumentException("scopeKey must contain 1..512 characters");
        }
        Objects.requireNonNull(ownerId, "ownerId cannot be null");
        Objects.requireNonNull(leaseId, "leaseId cannot be null");
        if (fencingToken < 1) throw new IllegalArgumentException("fencingToken must be positive");
    }
}
