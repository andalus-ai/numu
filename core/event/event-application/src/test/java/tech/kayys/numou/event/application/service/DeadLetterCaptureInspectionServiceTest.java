package tech.kayys.numou.event.application.service;

import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureInspectionAuthorizationPort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeadLetterCaptureInspectionServiceTest {
    private static final UUID TENANT = UUID.randomUUID();

    @Test
    void authorizesBeforeReadingTenantScopedCapture() {
        AtomicInteger reads = new AtomicInteger();
        DeadLetterCaptureStorePort store = new DeadLetterCaptureStorePort() {
            @Override public Uni<CaptureResult> capture(CapturedDeadLetter record) {
                return Uni.createFrom().item(CaptureResult.INSERTED);
            }
            @Override public Uni<Optional<CapturedDeadLetter>> find(UUID tenantId, String id) {
                reads.incrementAndGet();
                return Uni.createFrom().item(Optional.of(record()));
            }
        };
        DeadLetterCaptureInspectionAuthorizationPort authorization =
                (tenant, actor, id) -> Uni.createFrom().voidItem();
        var service = new DeadLetterCaptureInspectionService(authorization, store);

        assertEquals(Optional.of(record()),
                service.inspect(TENANT, "operator-1", "capture-1").await().indefinitely());
        assertEquals(1, reads.get());
    }

    @Test
    void deniedInspectionNeverReadsCaptureStore() {
        AtomicInteger reads = new AtomicInteger();
        DeadLetterCaptureStorePort store = new DeadLetterCaptureStorePort() {
            @Override public Uni<CaptureResult> capture(CapturedDeadLetter record) {
                return Uni.createFrom().item(CaptureResult.INSERTED);
            }
            @Override public Uni<Optional<CapturedDeadLetter>> find(UUID tenantId, String id) {
                reads.incrementAndGet();
                return Uni.createFrom().item(Optional.empty());
            }
        };
        DeadLetterCaptureInspectionAuthorizationPort authorization =
                (tenant, actor, id) -> Uni.createFrom().failure(new SecurityException("denied"));
        var service = new DeadLetterCaptureInspectionService(authorization, store);

        assertThrows(SecurityException.class, () ->
                service.inspect(TENANT, "operator-1", "capture-1").await().indefinitely());
        assertEquals(0, reads.get());
    }

    private static CapturedDeadLetter record() {
        return new CapturedDeadLetter("capture-1", "cluster-a", "orders", 0, 10,
                TENANT, "order.created", "payload", "failed", null, Instant.parse("2026-12-04T00:00:00Z"));
    }
}
