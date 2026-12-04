package tech.kayys.numou.event.spi.port;

import io.smallrye.mutiny.Uni;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Durable, tenant-scoped storage for trusted broker dead-letter captures. */
public interface DeadLetterCaptureStorePort {
    /** Stores a capture idempotently. Reusing its identity with different content must fail closed. */
    Uni<CaptureResult> capture(CapturedDeadLetter record);

    /** Returns a record only when both its stable identity and tenant match. */
    Uni<Optional<CapturedDeadLetter>> find(UUID tenantId, String deadLetterRecordId);

    record CapturedDeadLetter(
            String deadLetterRecordId,
            String clusterId,
            String sourceTopic,
            int sourcePartition,
            long sourceOffset,
            UUID tenantId,
            String eventType,
            String payload,
            String failureReason,
            String failureCause,
            Instant capturedAt) {
        public CapturedDeadLetter {
            require(deadLetterRecordId, "deadLetterRecordId", 500);
            require(clusterId, "clusterId", 200);
            require(sourceTopic, "sourceTopic", 249);
            if (sourcePartition < 0 || sourceOffset < 0) {
                throw new IllegalArgumentException("source partition and offset must be non-negative");
            }
            if (tenantId == null) throw new IllegalArgumentException("tenantId is required");
            require(eventType, "eventType", 200);
            require(payload, "payload", 1_048_576);
            require(failureReason, "failureReason", 1000);
            if (failureCause != null && failureCause.length() > 1000) {
                throw new IllegalArgumentException("failureCause exceeds 1000 characters");
            }
            if (capturedAt == null) throw new IllegalArgumentException("capturedAt is required");
        }

        private static void require(String value, String name, int max) {
            if (value == null || value.isBlank() || value.length() > max) {
                throw new IllegalArgumentException(name + " must be non-blank and at most " + max + " characters");
            }
        }
    }

    enum CaptureResult { INSERTED, ALREADY_CAPTURED }
}
