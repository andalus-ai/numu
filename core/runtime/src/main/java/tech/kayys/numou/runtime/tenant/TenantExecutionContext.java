package tech.kayys.numou.runtime.tenant;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;

/**
 * Host-created, bounded tenant execution scope. Implementations own security and
 * persistence context (for example transaction-local PostgreSQL RLS state).
 * A pooled-thread ThreadLocal must not be the sole tenant boundary.
 */
public interface TenantExecutionContext extends AutoCloseable {
    TenantId tenantId();
    Instant expiresAt();
    @Override void close() throws Exception;
}
