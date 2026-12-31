package tech.kayys.numou.reliability.lease;

import java.time.Instant;
import java.util.Objects;

/** A successfully acquired or renewed lease and its authoritative expiry. */
public record LeaseGrant(LeaseFence fence, Instant expiresAt) {
    public LeaseGrant {
        Objects.requireNonNull(fence, "fence cannot be null");
        Objects.requireNonNull(expiresAt, "expiresAt cannot be null");
    }
}
