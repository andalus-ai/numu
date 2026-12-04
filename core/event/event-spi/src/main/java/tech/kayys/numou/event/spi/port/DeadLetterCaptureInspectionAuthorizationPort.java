package tech.kayys.numou.event.spi.port;

import io.smallrye.mutiny.Uni;

import java.util.UUID;

/** Authorization boundary for operator inspection of captured dead-letter records. */
public interface DeadLetterCaptureInspectionAuthorizationPort {
    /** Implementations must deny by default and authorize the actor for this tenant and record. */
    Uni<Void> authorizeInspection(UUID tenantId, String actorId, String deadLetterRecordId);
}
