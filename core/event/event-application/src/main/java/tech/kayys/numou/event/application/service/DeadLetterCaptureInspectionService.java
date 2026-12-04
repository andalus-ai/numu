package tech.kayys.numou.event.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import io.smallrye.mutiny.Uni;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureInspectionAuthorizationPort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Authorizes before performing a tenant-scoped dead-letter capture lookup. */
@ApplicationScoped
public final class DeadLetterCaptureInspectionService {
    private final DeadLetterCaptureInspectionAuthorizationPort authorization;
    private final DeadLetterCaptureStorePort store;

    @Inject
    public DeadLetterCaptureInspectionService(
            DeadLetterCaptureInspectionAuthorizationPort authorization,
            DeadLetterCaptureStorePort store) {
        this.authorization = Objects.requireNonNull(authorization, "authorization is required");
        this.store = Objects.requireNonNull(store, "capture store is required");
    }

    public Uni<Optional<CapturedDeadLetter>> inspect(
            UUID tenantId, String actorId, String deadLetterRecordId) {
        if (tenantId == null) throw new IllegalArgumentException("tenantId is required");
        require(actorId, "actorId");
        require(deadLetterRecordId, "deadLetterRecordId");
        return authorization.authorizeInspection(tenantId, actorId, deadLetterRecordId)
                .chain(() -> store.find(tenantId, deadLetterRecordId));
    }

    private static void require(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
    }
}
