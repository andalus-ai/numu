package tech.kayys.numou.event.application.service;

import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.identifier.CorrelationId;
import tech.kayys.numou.event.domain.identifier.EventId;
import tech.kayys.numou.event.domain.valueobject.EventMetadata;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;
import tech.kayys.numou.event.spi.port.DeadLetterReplayAuthorizationPort;
import tech.kayys.numou.event.spi.port.DeadLetterReplayStorePort;
import tech.kayys.numou.event.spi.port.EventPublisherPort;
import tech.kayys.numou.event.spi.port.EventSerializerPort;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeadLetterCaptureReplayServiceTest {
    private static final UUID TENANT = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String RECORD_ID = "kdlq-source-42";
    private static final String PAYLOAD = "{\"event\":\"captured-original\"}";
    private static final String EVENT_TYPE = "order.created";

    @Test
    void replaysTheImmutableCapturedPayloadAfterAuthorization() throws Exception {
        Captures captures = new Captures(Optional.of(captured()));
        FakeReplayStore replayStore = new FakeReplayStore();
        AtomicInteger authorizations = new AtomicInteger();
        AtomicReference<EventEnvelope<? extends BusinessEvent>> published = new AtomicReference<>();
        EventEnvelope<TestEvent> envelope = envelope(TENANT);
        DeadLetterCaptureReplayService service = service(
                captures, replayStore, published, envelope,
                (tenant, actor, id) -> {
                    assertEquals(TENANT, tenant);
                    assertEquals("operator-1", actor);
                    assertEquals(RECORD_ID, id);
                    assertEquals(0, captures.reads.get(), "capture lookup must follow authorization");
                    authorizations.incrementAndGet();
                    return Uni.createFrom().voidItem();
                });

        var result = service.replay(TENANT, "operator-1", RECORD_ID, "recover after outage")
                .await().indefinitely();

        assertTrue(result.isPresent());
        assertEquals(DeadLetterReplayService.ReplayStatus.PUBLISHED, result.orElseThrow().status());
        assertEquals(1, authorizations.get());
        assertEquals(1, captures.reads.get());
        assertEquals(TENANT, captures.tenant.get());
        assertEquals(RECORD_ID, captures.recordId.get());
        assertEquals(sha256(PAYLOAD), replayStore.request.payloadSha256());
        assertEquals("recover after outage", replayStore.request.reason());
        assertEquals(EVENT_TYPE, replayStore.request.eventType());
        assertEquals(1, replayStore.claims.get());
        assertEquals(envelope, published.get());
        assertTrue(replayStore.completed);
    }

    @Test
    void authorizationFailureNeverReadsCaptureOrClaimsReplay() {
        Captures captures = new Captures(Optional.of(captured()));
        FakeReplayStore replayStore = new FakeReplayStore();
        AtomicReference<EventEnvelope<? extends BusinessEvent>> published = new AtomicReference<>();
        DeadLetterCaptureReplayService service = service(
                captures, replayStore, published, envelope(TENANT),
                (tenant, actor, id) -> Uni.createFrom().failure(new SecurityException("denied")));

        assertThrows(SecurityException.class, () ->
                service.replay(TENANT, "operator-1", RECORD_ID, "incident recovery").await().indefinitely());
        assertEquals(0, captures.reads.get());
        assertEquals(0, replayStore.claims.get());
        assertNull(published.get());
    }

    @Test
    void missingCaptureDoesNotCreateReplayClaim() {
        Captures captures = new Captures(Optional.empty());
        FakeReplayStore replayStore = new FakeReplayStore();
        AtomicReference<EventEnvelope<? extends BusinessEvent>> published = new AtomicReference<>();
        DeadLetterCaptureReplayService service = service(
                captures, replayStore, published, envelope(TENANT),
                (tenant, actor, id) -> Uni.createFrom().voidItem());

        var result = service.replay(TENANT, "operator-1", RECORD_ID, "incident recovery")
                .await().indefinitely();

        assertFalse(result.isPresent());
        assertEquals(1, captures.reads.get());
        assertEquals(0, replayStore.claims.get());
        assertEquals(null, published.get());
    }

    @Test
    void rejectsCaptureWhosePayloadDeserializesForAnotherTenant() {
        Captures captures = new Captures(Optional.of(captured()));
        FakeReplayStore replayStore = new FakeReplayStore();
        AtomicReference<EventEnvelope<? extends BusinessEvent>> published = new AtomicReference<>();
        DeadLetterCaptureReplayService service = service(
                captures, replayStore, published, envelope(UUID.randomUUID()),
                (tenant, actor, id) -> Uni.createFrom().voidItem());

        assertThrows(SecurityException.class, () ->
                service.replay(TENANT, "operator-1", RECORD_ID, "incident recovery").await().indefinitely());
        assertEquals(0, replayStore.claims.get());
        assertEquals(null, published.get());
    }

    private static DeadLetterCaptureReplayService service(
            Captures captures,
            FakeReplayStore replayStore,
            AtomicReference<EventEnvelope<? extends BusinessEvent>> published,
            EventEnvelope<TestEvent> envelope,
            DeadLetterReplayAuthorizationPort authorization) {
        EventSerializerPort serializer = new EventSerializerPort() {
            @Override public String serialize(EventEnvelope<? extends BusinessEvent> value) { return PAYLOAD; }
            @Override public EventEnvelope<? extends BusinessEvent> deserialize(String payload, String eventType) {
                assertEquals(PAYLOAD, payload);
                assertEquals(EVENT_TYPE, eventType);
                return envelope;
            }
        };
        EventPublisherPort publisher = new EventPublisherPort() {
            @Override public Uni<Void> publish(EventEnvelope<? extends BusinessEvent> value) {
                published.set(value);
                return Uni.createFrom().voidItem();
            }
            @Override public Uni<Void> publishAll(List<EventEnvelope<? extends BusinessEvent>> values) {
                return Uni.createFrom().voidItem();
            }
        };
        DeadLetterReplayService replay = new DeadLetterReplayService(authorization, replayStore, serializer, publisher);
        return new DeadLetterCaptureReplayService(captures, replay);
    }

    private static CapturedDeadLetter captured() {
        return new CapturedDeadLetter(RECORD_ID, "cluster-a", "orders.v1", 0, 42,
                TENANT, EVENT_TYPE, PAYLOAD, "handler retries exhausted", "IllegalStateException",
                Instant.parse("2026-12-04T00:00:00Z"));
    }

    private static EventEnvelope<TestEvent> envelope(UUID tenant) {
        EventMetadata metadata = new EventMetadata(EventId.generate(), CorrelationId.generate(), null,
                tenant, UUID.randomUUID(), "source-actor", "2026-12-04T00:00:00Z", "trace-42");
        return EventEnvelope.of(metadata, new TestEvent());
    }

    private static String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private static final class Captures implements DeadLetterCaptureStorePort {
        private final Optional<CapturedDeadLetter> result;
        private final AtomicInteger reads = new AtomicInteger();
        private final AtomicReference<UUID> tenant = new AtomicReference<>();
        private final AtomicReference<String> recordId = new AtomicReference<>();

        private Captures(Optional<CapturedDeadLetter> result) { this.result = result; }

        @Override public Uni<CaptureResult> capture(CapturedDeadLetter record) {
            return Uni.createFrom().item(CaptureResult.INSERTED);
        }

        @Override public Uni<Optional<CapturedDeadLetter>> find(UUID tenantId, String id) {
            reads.incrementAndGet();
            tenant.set(tenantId);
            recordId.set(id);
            return Uni.createFrom().item(result);
        }
    }

    private static final class FakeReplayStore implements DeadLetterReplayStorePort {
        private final AtomicInteger claims = new AtomicInteger();
        private ReplayRequest request;
        private boolean completed;

        @Override public Uni<ReplayClaim> beginReplay(ReplayRequest value) {
            claims.incrementAndGet();
            request = value;
            return Uni.createFrom().item(new ReplayClaim(value.deadLetterRecordId(),
                    value.tenantId(), "fenced-token", 1, ClaimStatus.ACQUIRED));
        }

        @Override public Uni<Void> completeReplay(ReplayClaim claim) {
            completed = true;
            return Uni.createFrom().voidItem();
        }

        @Override public Uni<Void> failReplay(ReplayClaim claim, String failureCode) {
            return Uni.createFrom().voidItem();
        }
    }

    private static final class TestEvent implements BusinessEvent {
        @Override public UUID eventId() { return UUID.fromString("22222222-2222-2222-2222-222222222222"); }
        @Override public Instant occurredAt() { return Instant.parse("2026-12-04T00:00:00Z"); }
        @Override public String eventType() { return EVENT_TYPE; }
        @Override public EventVersion eventVersion() { return EventVersion.V1; }
    }
}
