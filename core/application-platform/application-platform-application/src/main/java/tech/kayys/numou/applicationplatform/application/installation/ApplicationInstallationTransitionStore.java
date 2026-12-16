package tech.kayys.numou.applicationplatform.application.installation;

import tech.kayys.numou.applicationplatform.domain.installation.ApplicationInstallation;
import tech.kayys.numou.applicationplatform.domain.installation.ApplicationInstallationId;
import tech.kayys.numou.applicationplatform.domain.installation.ApplicationInstallationTransition;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/** Tenant-scoped aggregate read and compare-and-set transition persistence boundary. */
public interface ApplicationInstallationTransitionStore {
    CompletionStage<Optional<ApplicationInstallation>> find(TenantId tenantId, ApplicationInstallationId id);
    CompletionStage<Boolean> appendTransition(ApplicationInstallation installation,
            ApplicationInstallationTransition transition, long expectedRevision);
    /**
     * Persists a worker transition only while the worker still owns the unexpired
     * outbox lease. Implementations must lock/fence the lease in the same transaction
     * as the aggregate transition and its history/outbox append.
     */
    CompletionStage<Boolean> appendTransitionFenced(ApplicationInstallation installation,
            ApplicationInstallationTransition transition, long expectedRevision,
            UUID eventId, String workerId, UUID leaseToken, Instant now);
}
