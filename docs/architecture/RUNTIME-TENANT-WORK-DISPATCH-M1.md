# Runtime Tenant Work Dispatch — M1 Execution Boundary

- Status: implementation proposal in review.
- Owner: numou-runtime-host (framework-neutral execution boundary).
- Consumers: optional capabilities and product composition roots.
- Runtime baseline: Java 21, Quarkus 4.0.2 platform BOM.
- Scope: safely execute one discovered tenant work candidate inside a host-created tenant scope.

## Ownership

The runtime host owns lifecycle and execution composition. It does not own tenant lifecycle, tenant discovery, workload eligibility, authorization policy, or capability business behavior.

The control-plane/host adapter supplies candidates and implements TenantExecutionContextProvider. A candidate is a discovery hint, not an authorization grant. The provider must revalidate current tenant status, workload eligibility, authorization and expiry immediately before opening the execution scope.

TenantRepository remains a tenant aggregate CRUD port. It must not be repurposed as an unrestricted global work-discovery API. A future tenant work source must be a dedicated, explicitly privileged and bounded control-plane contract.

## Execution contract

1. TenantWorkCandidate identifies tenant, workload type, work item, due time, expiry and source revision.
2. TenantWorkExecutionService rejects candidates that are not yet due or have expired.
3. The trusted provider revalidates the candidate and opens a TenantExecutionContext.
4. The service verifies that the context tenant matches the candidate and that the context has not expired.
5. The handler executes asynchronously only with the supplied context.
6. The service awaits asynchronous context cleanup after completion, including handler failure and validation failure. Cleanup failures are attached as suppressed failures when another failure already exists.

The context implementation owns transaction/session/RLS propagation. It must not use a pooled-thread ThreadLocal as its sole tenant boundary. The scope must remain valid through asynchronous handler completion and asynchronous cleanup; it must be isolated from unrelated work.

## Explicit non-goals

- No global tenant enumeration or tenant repository scan.
- No tenant authorization bypass based on a UUID or possession of a candidate.
- No generic polling scheduler, fair queue, per-tenant quota, distributed admission control or cluster-wide concurrency claim in M1.
- No Quarkus timer or scheduler dependency in the framework-neutral runtime module.
- No dependency from runtime core to Developer API Catalog or any business capability.
- No replacement for capability-owned leases, idempotency or durable retry policies.

## Next integration gates

1. Define a dedicated, privileged, bounded source for eligible tenant work in the owning control-plane capability.
2. Implement and test a concrete execution-context provider that binds the tenant to the database transaction/session and reactive execution context.
3. Adapt Developer API Catalog's one-page worker to TenantWorkHandler; preserve its existing database lease/fencing as the durable run-ownership authority.
4. Add host-owned fair dispatch, per-tenant quotas/backpressure and distributed admission only after the source and context contracts are proven.
5. Verify multi-replica behavior with PostgreSQL integration tests; process-local queue limits are not a cluster-wide guarantee.

## Verification

Runtime-host unit tests cover due/expiry checks, tenant mismatch rejection, asynchronous handler failure and context cleanup. The complete Core Java 21 Maven reactor and architecture/CI workflows remain the acceptance gate.
