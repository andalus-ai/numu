package tech.kayys.numou.reliability.spi.port;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.reliability.outbox.OutboxClaim;

/** Drains leased outbox claims to the message transport. */
public interface OutboxRelayPort {
    Uni<Void> relay(OutboxClaim claim);
    Uni<Integer> runOnce();
    /**
     * Runs one relay pass restricted to a single tenant. Legacy implementations fail closed
     * until they provide a tenant-aware store claim path.
     */
    default Uni<Integer> runOnce(java.util.UUID tenantId) {
        return Uni.createFrom().failure(new UnsupportedOperationException(
                "Tenant-scoped outbox relay is not supported by this implementation"));
    }
}
