package tech.kayys.numou.event.adapter.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.security.Principal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.application.service.DeadLetterCaptureInspectionService;
import tech.kayys.numou.event.application.service.DeadLetterCaptureReplayService;
import tech.kayys.numou.event.application.service.DeadLetterReplayService;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureInspectionAuthorizationPort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;
import tech.kayys.numou.event.spi.port.DeadLetterReplayAuthorizationPort;
import tech.kayys.numou.event.spi.port.DeadLetterReplayStorePort;
import tech.kayys.numou.event.spi.port.EventPublisherPort;
import tech.kayys.numou.event.spi.port.EventSerializerPort;

/**
 * Exercises the composition a production host must provide: real Event
 * application services wired to explicit ports and then injected into the
 * REST resource. No application-service mocks are used in this test.
 */
class DeadLetterOperatorHostCompositionTest {
    private static final UUID TENANT =
            UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final String RECORD = "capture-host-composition-1";

    @Test
    void inspectionUsesRealApplicationServiceAndTenantScopedCaptureStore() {
        List<String> calls = new ArrayList<>();
        CapturedDeadLetter capture = capture();
        DeadLetterCaptureStorePort captures = new InMemoryCaptureStore(capture, calls);
        DeadLetterCaptureInspectionAuthorizationPort inspectionAuthorization =
                (tenant, actor, record) -> {
                    calls.add("authorize-inspection:" + tenant + ":" + actor + ":" + record);
                    return Uni.createFrom().voidItem();
                };
        DeadLetterCaptureInspectionService inspection =
                new DeadLetterCaptureInspectionService(inspectionAuthorization, captures);
        DeadLetterCaptureReplayService replay = replayService(captures, calls);

        DeadLetterOperatorResource resource =
                new DeadLetterOperatorResource(inspection, replay, () -> TENANT);

        Response response = resource.inspect(RECORD, operator()).await().indefinitely();

        assertEquals(200, response.getStatus());
        DeadLetterOperatorResource.CaptureView view =
                (DeadLetterOperatorResource.CaptureView) response.getEntity();
        assertEquals(TENANT, view.tenantId());
        assertEquals("operator-host-1", calls.get(0).substring(
                calls.get(0).indexOf(":operator-host-1") + 1,
                calls.get(0).lastIndexOf(":")));
        assertEquals("authorize-inspection:" + TENANT + ":operator-host-1:" + RECORD, calls.get(0));
        assertEquals("capture:" + TENANT + ":" + RECORD, calls.get(1));
        assertEquals("original-event-payload", view.payload());
    }

    @Test
    void replayAuthorizesBeforeTenantScopedLookupAndDoesNotClaimMissingCapture() {
        List<String> calls = new ArrayList<>();
        DeadLetterCaptureStorePort captures = new InMemoryCaptureStore(null, calls);
        DeadLetterCaptureReplayService replay = replayService(captures, calls);
        DeadLetterCaptureInspectionService inspection =
                new DeadLetterCaptureInspectionService((tenant, actor, record) ->
                        Uni.createFrom().voidItem(), captures);
        DeadLetterOperatorResource resource =
                new DeadLetterOperatorResource(inspection, replay, () -> TENANT);

        Response response = resource.replay(RECORD,
                new DeadLetterOperatorResource.ReplayRequest("recover after review"),
                operator()).await().indefinitely();

        assertEquals(404, response.getStatus());
        assertEquals("authorize-replay:" + TENANT + ":operator-host-1:" + RECORD, calls.get(0));
        assertEquals("capture:" + TENANT + ":" + RECORD, calls.get(1));
        assertFalse(calls.stream().anyMatch(call -> call.startsWith("begin-replay:")));
        assertTrue(calls.size() == 2);
    }

    private static DeadLetterCaptureReplayService replayService(
            DeadLetterCaptureStorePort captures, List<String> calls) {
        DeadLetterReplayAuthorizationPort replayAuthorization = (tenant, actor, record) -> {
            calls.add("authorize-replay:" + tenant + ":" + actor + ":" + record);
            return Uni.createFrom().voidItem();
        };
        DeadLetterReplayStorePort replayStore = new DeadLetterReplayStorePort() {
            @Override
            public Uni<ReplayClaim> beginReplay(ReplayRequest request) {
                calls.add("begin-replay:" + request.deadLetterRecordId());
                return Uni.createFrom().failure(new AssertionError("missing capture must not claim replay"));
            }

            @Override
            public Uni<Void> completeReplay(ReplayClaim claim) {
                return Uni.createFrom().voidItem();
            }

            @Override
            public Uni<Void> failReplay(ReplayClaim claim, String failureCode) {
                return Uni.createFrom().voidItem();
            }
        };
        EventSerializerPort serializer = new EventSerializerPort() {
            @Override
            public String serialize(EventEnvelope<? extends BusinessEvent> envelope) {
                throw new UnsupportedOperationException("not used by missing-capture composition test");
            }

            @Override
            public EventEnvelope<? extends BusinessEvent> deserialize(String payload, String eventType) {
                throw new UnsupportedOperationException("not used by missing-capture composition test");
            }
        };
        EventPublisherPort publisher = new EventPublisherPort() {
            @Override
            public Uni<Void> publish(EventEnvelope<? extends BusinessEvent> envelope) {
                return Uni.createFrom().failure(new AssertionError("missing capture must not publish"));
            }

            @Override
            public Uni<Void> publishAll(List<EventEnvelope<? extends BusinessEvent>> envelopes) {
                return Uni.createFrom().failure(new AssertionError("not used"));
            }
        };
        DeadLetterReplayService replay = new DeadLetterReplayService(
                replayAuthorization, replayStore, serializer, publisher);
        return new DeadLetterCaptureReplayService(captures, replay);
    }

    private static CapturedDeadLetter capture() {
        return new CapturedDeadLetter(RECORD, "cluster-host", "orders.v1", 0, 41,
                TENANT, "order.created", "original-event-payload", "handler failed",
                "IllegalStateException", Instant.parse("2026-12-04T00:00:00Z"));
    }

    private static SecurityContext operator() {
        Principal principal = () -> "operator-host-1";
        return new SecurityContext() {
            @Override public Principal getUserPrincipal() { return principal; }
            @Override public boolean isUserInRole(String role) { return "platform-operations".equals(role); }
            @Override public boolean isSecure() { return true; }
            @Override public String getAuthenticationScheme() { return "test"; }
        };
    }

    private static final class InMemoryCaptureStore implements DeadLetterCaptureStorePort {
        private final CapturedDeadLetter capture;
        private final List<String> calls;

        private InMemoryCaptureStore(CapturedDeadLetter capture, List<String> calls) {
            this.capture = capture;
            this.calls = calls;
        }

        @Override
        public Uni<CaptureResult> capture(CapturedDeadLetter record) {
            return Uni.createFrom().item(CaptureResult.INSERTED);
        }

        @Override
        public Uni<Optional<CapturedDeadLetter>> find(UUID tenantId, String recordId) {
            calls.add("capture:" + tenantId + ":" + recordId);
            if (capture == null || !capture.tenantId().equals(tenantId)
                    || !capture.deadLetterRecordId().equals(recordId)) {
                return Uni.createFrom().item(Optional.empty());
            }
            return Uni.createFrom().item(Optional.of(capture));
        }
    }
}
