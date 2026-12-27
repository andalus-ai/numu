package tech.kayys.numou.runtime.tenant;

import java.util.concurrent.CompletionStage;

/**
 * Trusted host/control-plane adapter. It must revalidate current tenant status,
 * workload eligibility, authorization and expiry before opening a scope.
 */
@FunctionalInterface
public interface TenantExecutionContextProvider {
    CompletionStage<TenantExecutionContext> open(TenantWorkCandidate candidate);
}
