package tech.kayys.numou.event.adapter.rest;

import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.mockito.Mockito;
import tech.kayys.numou.event.application.service.DeadLetterCaptureInspectionService;
import tech.kayys.numou.event.application.service.DeadLetterCaptureReplayService;

/**
 * Test-only CDI composition for exercising the actual Quarkus HTTP resource.
 * Production hosts must provide their own tenant resolver and application services.
 */
@Dependent
public class DeadLetterOperatorTestBeans {
    private static final UUID TEST_TENANT =
            UUID.fromString("11111111-1111-1111-1111-111111111111");

    private final AtomicReference<UUID> tenantId = new AtomicReference<>(TEST_TENANT);
    private final DeadLetterCaptureInspectionService inspection =
            Mockito.mock(DeadLetterCaptureInspectionService.class);
    private final DeadLetterCaptureReplayService replay =
            Mockito.mock(DeadLetterCaptureReplayService.class);
    private final DeadLetterOperatorTenantContext tenantContext = tenantId::get;

    @Produces
    @Singleton
    DeadLetterCaptureInspectionService inspectionService() {
        return inspection;
    }

    @Produces
    @Singleton
    DeadLetterCaptureReplayService replayService() {
        return replay;
    }

    @Produces
    @Singleton
    DeadLetterOperatorTenantContext tenantContext() {
        return tenantContext;
    }

    void reset() {
        tenantId.set(TEST_TENANT);
        Mockito.reset(inspection, replay);
    }

    void clearTenant() {
        tenantId.set(null);
    }

    DeadLetterCaptureInspectionService inspection() {
        return inspection;
    }

    DeadLetterCaptureReplayService replay() {
        return replay;
    }

    static UUID testTenant() {
        return TEST_TENANT;
    }
}
