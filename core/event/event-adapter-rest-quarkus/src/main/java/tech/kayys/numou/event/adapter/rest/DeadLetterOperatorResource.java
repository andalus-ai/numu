package tech.kayys.numou.event.adapter.rest;

import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import tech.kayys.numou.event.application.service.DeadLetterCaptureInspectionService;
import tech.kayys.numou.event.application.service.DeadLetterCaptureReplayService;
import tech.kayys.numou.event.application.service.DeadLetterReplayService;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;

import java.util.UUID;
import io.smallrye.mutiny.Uni;

/**
 * Authenticated operator transport for trusted dead-letter inspection and replay.
 * Host authentication, tenant context propagation, and service composition are
 * required; action-level authorization remains in the application services.
 */
@Path("/internal/operations/events/dead-letters")
@ApplicationScoped
@RolesAllowed("platform-operations")
@Produces(MediaType.APPLICATION_JSON)
public class DeadLetterOperatorResource {
    private final DeadLetterCaptureInspectionService inspection;
    private final DeadLetterCaptureReplayService replay;
    private final DeadLetterOperatorTenantContext tenantContext;

    @Inject
    public DeadLetterOperatorResource(
            DeadLetterCaptureInspectionService inspection,
            DeadLetterCaptureReplayService replay,
            DeadLetterOperatorTenantContext tenantContext) {
        this.inspection = inspection;
        this.replay = replay;
        this.tenantContext = tenantContext;
    }

    @GET
    @Path("/{recordId}")
    public Uni<Response> inspect(@PathParam("recordId") String recordId, @Context SecurityContext security) {
        String actorId = authenticatedActor(security);
        UUID tenantId = requiredTenant();
        return inspection.inspect(tenantId, actorId, recordId)
                .onItem().transform(found -> found
                        .map(CaptureView::from)
                        .map(view -> noStore(Response.ok(view)).build())
                        .orElseThrow(() -> new NotFoundException("Dead-letter capture not found")));
    }

    @POST
    @Path("/{recordId}/replay")
    @Consumes(MediaType.APPLICATION_JSON)
    public Uni<Response> replay(
            @PathParam("recordId") String recordId,
            ReplayRequest request,
            @Context SecurityContext security) {
        String actorId = authenticatedActor(security);
        UUID tenantId = requiredTenant();
        if (request == null || request.reason() == null
                || request.reason().isBlank() || request.reason().trim().length() > 1000) {
            throw new BadRequestException("A replay reason of 1 to 1000 characters is required");
        }

        return replay.replay(tenantId, actorId, recordId, request.reason())
                .onItem().transform(found -> {
                    var result = found.orElseThrow(() -> new NotFoundException("Dead-letter capture not found"));
                    ReplayAccepted accepted = new ReplayAccepted(recordId, result.status().name(), result.attempt());
                    Response.ResponseBuilder response = switch (result.status()) {
                        case PUBLISHED -> Response.accepted(accepted);
                        case ALREADY_PUBLISHED -> Response.ok(accepted);
                        case IN_PROGRESS -> Response.status(Response.Status.CONFLICT).entity(accepted);
                    };
                    return noStore(response).build();
                });
    }

    private static Response.ResponseBuilder noStore(Response.ResponseBuilder response) {
        return response.header("Cache-Control", "no-store")
                .header("Pragma", "no-cache");
    }

    private UUID requiredTenant() {
        UUID tenantId = tenantContext.currentTenantId();
        if (tenantId == null) throw new ForbiddenException("Authenticated tenant context is required");
        return tenantId;
    }

    private static String authenticatedActor(SecurityContext security) {
        if (security == null || security.getUserPrincipal() == null
                || security.getUserPrincipal().getName() == null
                || security.getUserPrincipal().getName().isBlank()) {
            throw new ForbiddenException("Authenticated operator identity is required");
        }
        return security.getUserPrincipal().getName();
    }

    public record ReplayRequest(String reason) { }

    public record ReplayAccepted(String recordId, String status, int attempt) { }

    public record CaptureView(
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
            java.time.Instant capturedAt) {
        static CaptureView from(CapturedDeadLetter record) {
            return new CaptureView(record.deadLetterRecordId(), record.clusterId(),
                    record.sourceTopic(), record.sourcePartition(), record.sourceOffset(),
                    record.tenantId(), record.eventType(), record.payload(),
                    record.failureReason(), record.failureCause(), record.capturedAt());
        }
    }
}
