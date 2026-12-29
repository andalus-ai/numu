package tech.kayys.numou.runtime.tenant;

import java.util.concurrent.CompletionStage;

/**
 * Privileged, bounded source of work candidates for explicitly enabled workload types.
 *
 * Implementations belong to the control-plane or capability that owns the durable work
 * records. They must enforce their own privileged access policy, return a stable bounded
 * page, and bind opaque cursors to the query filters and snapshot revision. This is not
 * a tenant-directory API and must not be implemented by scanning TenantRepository.
 */
@FunctionalInterface
public interface TenantWorkSource {
    CompletionStage<TenantWorkPage> fetchNext(TenantWorkQuery query);
}
