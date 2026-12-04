package tech.kayys.numou.event.application.service;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.event.application.command.ReplayDeadLetterCommand;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;
import tech.kayys.numou.event.spi.port.DeadLetterReplayAuthorizationPort;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Replays only the immutable payload captured from a trusted broker DLQ record.
 * Authorization is completed before the capture store is queried.
 */
public final class DeadLetterCaptureReplayService {
    private final DeadLetterReplayAuthorizationPort authorization;
    private final DeadLetterCaptureStorePort captures;
    private final DeadLetterReplayService replay;

    public DeadLetterCaptureReplayService(
            DeadLetterReplayAuthorizationPort authorization,
            DeadLetterCaptureStorePort captures,
            DeadLetterReplayService replay) {
        this.authorization = Objects.requireNonNull(authorization, "authorization is required");
        this.captures = Objects.requireNonNull(captures, "capture store is required");
        this.replay = Objects.requireNonNull(replay, "replay service is required");
    }

    /**
     * Returns empty when the capture does not exist in the authorized tenant.
     * The caller supplies only the operator's reason; event type and payload
     * always come from the immutable capture snapshot.
     */
    public Uni<Optional<DeadLetterReplayService.ReplayResult>> replay(
            UUID tenantId, String actorId, String deadLetterRecordId, String reason) {
        if (tenantId == null) throw new IllegalArgumentException("tenantId is required");
        require(actorId, "actorId");
        require(deadLetterRecordId, "deadLetterRecordId");
        require(reason, "reason");
        if (reason.length() > 1000) throw new IllegalArgumentException("reason exceeds 1000 characters");

        return authorization.authorizeReplay(tenantId, actorId, deadLetterRecordId)
                .chain(() -> captures.find(tenantId, deadLetterRecordId))
                .chain(found -> {
                    if (found.isEmpty()) {
                        return Uni.createFrom().<Optional<DeadLetterReplayService.ReplayResult>>item(Optional.empty());
                    }
                    CapturedDeadLetter captured = found.orElseThrow();
                    ReplayDeadLetterCommand command = new ReplayDeadLetterCommand(
                            captured.deadLetterRecordId(), tenantId, actorId, reason,
                            captured.eventType(), captured.payload());
                    return replay.replayAuthorized(command).map(Optional::of);
                });
    }

    private static void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}
