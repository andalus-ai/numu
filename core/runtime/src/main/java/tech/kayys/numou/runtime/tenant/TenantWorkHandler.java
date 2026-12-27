package tech.kayys.numou.runtime.tenant;

import java.util.concurrent.CompletionStage;

/** Executes one work item only inside the supplied validated tenant scope. */
@FunctionalInterface
public interface TenantWorkHandler {
    CompletionStage<Void> execute(TenantWorkCandidate candidate, TenantExecutionContext context);
}
