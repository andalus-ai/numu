package tech.kayys.numou.event.adapter.rest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.application.service.DeadLetterCaptureInspectionService;
import tech.kayys.numou.event.application.service.DeadLetterCaptureReplayService;
import tech.kayys.numou.event.application.service.DeadLetterReplayService;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;

import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.security.Principal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeadLetterOperatorResourceTest {
    private static final UUID TENANT = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String ACTOR = "operator-7";
    private static final String RECORD = "kdlq-cluster-topic-0-17";

    private DeadLetterCaptureInspectionService inspection;
    private DeadLetterCaptureReplayService replay;
    private DeadLetterOperatorTenantContext tenantContext;
    private SecurityContext security;
    private DeadLetterOperatorResource resource;

    @BeforeEach
    void setUp() {
        inspection = mock(DeadLetterCaptureInspectionService.class);
        replay = mock(DeadLetterCaptureReplayService.class);
        tenantContext = mock(DeadLetterOperatorTenantContext.class);
        security = mock(SecurityContext.class);
        Principal principal = () -> ACTOR;
        when(security.getUserPrincipal()).thenReturn(principal);
        when(tenantContext.currentTenantId()).thenReturn(TENANT);
        resource = new DeadLetterOperatorResource(inspection, replay, tenantContext);
    }

    @Test
    void inspectionUsesAuthenticatedActorAndTrustedTenantContext() {
        CapturedDeadLetter capture = capture();
        when(inspection.inspect(TENANT, ACTOR, RECORD))
                .thenReturn(io.smallrye.mutiny.Uni.createFrom().item(Optional.of(capture)));

        Response response = resource.inspect(RECORD, security).await().indefinitely();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeaderString("Cache-Control")).isEqualTo("no-store");
        DeadLetterOperatorResource.CaptureView view =
                (DeadLetterOperatorResource.CaptureView) response.getEntity();
        assertThat(view.tenantId()).isEqualTo(TENANT);
        assertThat(view.payload()).isEqualTo("original-payload");
        verify(inspection).inspect(TENANT, ACTOR, RECORD);
    }

    @Test
    void inspectionReturnsNotFoundForUnknownTenantScopedRecord() {
        when(inspection.inspect(TENANT, ACTOR, RECORD))
                .thenReturn(io.smallrye.mutiny.Uni.createFrom().item(Optional.empty()));

        assertThrows(NotFoundException.class, () -> resource.inspect(RECORD, security).await().indefinitely());
    }

    @Test
    void replayAcceptsOnlyReasonAndUsesAuthenticatedContext() {
        when(replay.replay(TENANT, ACTOR, RECORD, "recover after outage"))
                .thenReturn(io.smallrye.mutiny.Uni.createFrom().item(Optional.of(
                        new DeadLetterReplayService.ReplayResult(
                                DeadLetterReplayService.ReplayStatus.PUBLISHED, 2))));

        Response response = resource.replay(RECORD,
                new DeadLetterOperatorResource.ReplayRequest("recover after outage"), security).await().indefinitely();

        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(response.getHeaderString("Cache-Control")).isEqualTo("no-store");
        verify(replay).replay(TENANT, ACTOR, RECORD, "recover after outage");
    }

    @Test
    void missingAuthenticatedPrincipalFailsClosed() {
        when(security.getUserPrincipal()).thenReturn(null);
        assertThrows(jakarta.ws.rs.ForbiddenException.class, () -> resource.inspect(RECORD, security));
    }

    @Test
    void activeReplayLeaseReturnsConflict() {
        when(replay.replay(TENANT, ACTOR, RECORD, "operator retry"))
                .thenReturn(io.smallrye.mutiny.Uni.createFrom().item(Optional.of(
                        new DeadLetterReplayService.ReplayResult(
                                DeadLetterReplayService.ReplayStatus.IN_PROGRESS, 3))));

        Response response = resource.replay(RECORD,
                new DeadLetterOperatorResource.ReplayRequest("operator retry"), security).await().indefinitely();

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getHeaderString("Cache-Control")).isEqualTo("no-store");
    }

    @Test
    void missingCaptureDoesNotReturnAcceptedReplay() {
        when(replay.replay(TENANT, ACTOR, RECORD, "operator retry"))
                .thenReturn(io.smallrye.mutiny.Uni.createFrom().item(Optional.empty()));

        assertThrows(NotFoundException.class, () -> resource.replay(RECORD,
                new DeadLetterOperatorResource.ReplayRequest("operator retry"), security).await().indefinitely());
    }

    @Test
    void missingTenantContextFailsClosed() {
        when(tenantContext.currentTenantId()).thenReturn(null);
        assertThrows(jakarta.ws.rs.ForbiddenException.class, () -> resource.inspect(RECORD, security));
    }

    @Test
    void rejectsBlankReplayReasonBeforeCallingApplicationService() {
        assertThrows(jakarta.ws.rs.BadRequestException.class, () ->
                resource.replay(RECORD, new DeadLetterOperatorResource.ReplayRequest("  "), security));
    }

    private static CapturedDeadLetter capture() {
        return new CapturedDeadLetter(RECORD, "cluster-a", "orders.v1", 0, 17,
                TENANT, "order.created", "original-payload", "handler failed",
                "IllegalStateException", Instant.parse("2026-12-04T00:00:00Z"));
    }
}
