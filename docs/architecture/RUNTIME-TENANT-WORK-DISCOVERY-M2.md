# Runtime Tenant Work Discovery — M2 Bounded Source Contract

- Status: contract implemented; concrete source adapters remain capability/control-plane owned.
- Owner: runtime host defines the neutral paging contract; each durable workload owner implements its own source.
- Runtime baseline: Java 21.
- Scope: request and validate one bounded page of eligible tenant work without exposing tenant-directory enumeration.

## Ownership and trust

The durable record owner is the only appropriate implementation owner for a work source. A source may return tenant identifiers only for work items it is authorized to expose to the configured host. It must not be implemented by scanning `TenantRepository`, querying the tenant aggregate table as a general work directory, or enumerating every tenant and asking capabilities whether they have work.

The source contract is privileged. Composition roots must register only trusted implementations and explicitly allowlist workload types. A candidate is still a discovery hint, never an authorization grant. `TenantExecutionContextProvider` must revalidate tenant state, workload eligibility, actor/system authority and candidate expiry immediately before opening a tenant scope.

The existing `PostgresTenantRepository` persists the tenant aggregate only. It is not a work source. Its tenant table does not represent due work, workload registration, per-capability eligibility, or a stable work cursor. Do not extend that repository with global work-discovery methods.

## Contract

- `TenantWorkQuery` carries an explicit as-of instant, a bounded page size (1–500), a non-empty allowlist of workload types, and an opaque optional cursor. Continuation requests must carry the snapshot revision returned by the prior page; cursor and snapshot revision are supplied together.
- `TenantWorkSource` is implemented by the control-plane or capability that owns the durable work records. It returns one bounded page asynchronously.
- `TenantWorkPage` carries immutable candidates, a source snapshot revision, and an opaque next cursor.
- A non-terminal cursor must be bound by the source to the same filter and snapshot boundary. The source must provide deterministic keyset ordering and must not silently restart or move the snapshot between pages. Runtime rejects a continuation page whose snapshot revision differs from the prior page and provides `nextPage` to carry the original query scope forward.
- `TenantWorkDiscoveryService` validates page size, workload allowlist, as-of/due/expiry bounds, duplicate candidate identities, and cursor advancement.
- An empty page is terminal; it cannot carry a next cursor. This avoids unbounded empty-page polling loops.
- Cursors are opaque, bounded in size, and must not be parsed or synthesized by the runtime host. Implementations should authenticate or encrypt cursor state where it contains sensitive identifiers or query state.

## Security and operational requirements for adapters

A concrete source adapter must document and test:

1. Its privileged database role/service identity and least-privilege grants.
2. The durable work table/index and workload ownership boundary it queries.
3. Stable keyset ordering, snapshot/revision semantics, cursor integrity and cursor expiry.
4. Query timeout, statement timeout, maximum page size and bounded memory use.
5. Tenant lifecycle/eligibility filtering at discovery time, with mandatory revalidation at execution time.
6. No reliance on tenant UUID possession as authorization; no use of ordinary tenant CRUD ports for cross-tenant enumeration.
7. Multi-replica behavior and interaction with capability-owned leases, fencing tokens and idempotency.

The runtime contract does not claim cluster-wide fairness, concurrency limits, or exclusive ownership. Discovery is not a lease. Durable claim/lease acquisition and fencing remain with the capability that owns the work item.

## Current implementation boundary

The contract and validation service are implemented in `core/runtime`. No generic PostgreSQL source is included because the repository has no neutral durable work table or platform-owned workload registry to query. The existing tenancy PostgreSQL adapter only persists tenant aggregates. A generic adapter here would either invent a second owner for capability work or turn tenancy into an unsafe global work directory.

The next concrete integration should be the Developer API Catalog's own due-work source, using its existing tenant-scoped records and lease/fencing rules. The host may invoke that source through this bounded contract only if the catalog can expose an explicit trusted host adapter without leaking its persistence model.

## Verification

Unit tests cover bounded query construction, allowlist normalization, page-size enforcement, workload/time filtering, duplicate candidate rejection, cursor progress, and snapshot-revision continuity across pages. Adapter acceptance additionally requires PostgreSQL integration tests against the actual owning capability schema; runtime unit tests do not establish persistence or multi-replica guarantees.
