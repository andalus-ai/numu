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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

        assertThat(service.inspect(TENANT, "operator-1", "capture-1").await().indefinitely())
                .contains(record());
        assertThat(reads).hasValue(1);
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

        assertThatThrownBy(() -> service.inspect(TENANT, "operator-1", "capture-1")
                .await().indefinitely()).isInstanceOf(SecurityException.class);
        assertThat(reads).hasValue(0);
    }

    private static CapturedDeadLetter record() {
        return new CapturedDeadLetter("capture-1", "cluster-a", "orders", 0, 10,
                TENANT, "order.created", "payload", "failed", null, Instant.parse("2026-12-04T00:00:00Z"));
    }
}
