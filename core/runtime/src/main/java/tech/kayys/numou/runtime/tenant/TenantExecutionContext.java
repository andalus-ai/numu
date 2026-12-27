package tech.kayys.numou.runtime.tenant;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.concurrent.CompletionStage;

/**
 * Host-created, bounded tenant execution scope. Implementations own security and
 * persistence context (for example transaction-local PostgreSQL RLS state).
 * A pooled-thread ThreadLocal must not be the sole tenant boundary.
 */
public interface TenantExecutionContext {
    TenantId tenantId();
    Instant expiresAt();

    /** Asynchronously releases the scope after all work using it has completed. */
    CompletionStage<Void> close();
}
