package tech.kayys.numou.runtime.tenant;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/** Immutable discovery hint; it is not an authorization grant. */
public record TenantWorkCandidate(TenantId tenantId, String workloadType, String workItemId,
                                  Instant dueAt, Instant expiresAt, String sourceRevision) {
    public TenantWorkCandidate {
        Objects.requireNonNull(tenantId, "Tenant ID is required");
        workloadType = requireText(workloadType, "Workload type");
        workItemId = requireText(workItemId, "Work item ID");
        Objects.requireNonNull(dueAt, "Due time is required");
        Objects.requireNonNull(expiresAt, "Expiry time is required");
        sourceRevision = requireText(sourceRevision, "Source revision");
        if (!expiresAt.isAfter(dueAt)) {
            throw new IllegalArgumentException("Candidate expiry must be after its due time");
        }
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " must not be blank");
        return value.trim();
    }
}
