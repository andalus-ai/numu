# M5l — API Artifact Reconciliation

**Status:** Proposed milestone contract  
**Capability:** Developer API Catalog  
**Depends on:** M5h artifact lifecycle registry, M5i cleanup worker and audit, M5k retention/legal-hold governance  
**Scope:** Read-only detection and durable reporting; no automatic object deletion

## 1. Problem

The catalog protects registered and published OpenAPI artifacts, and the cleanup worker deletes only explicitly abandoned artifacts after retention and lease checks. A remaining operational gap is detecting divergence between catalog metadata and the shared Document Storage capability.

Examples include:
- a registered artifact whose object is missing;
- an object whose bytes no longer match the catalog SHA-256 or immutable metadata;
- an object uploaded successfully but never registered because the registration request failed;
- storage objects that cannot be associated with a catalog artifact.

Age alone is not evidence that an artifact is abandoned. Reconciliation must not turn an old object into a deletion candidate without proving ownership and reference state.

## 2. Ownership and boundaries

- Developer API Catalog owns API product/version references, artifact identity metadata, lifecycle policy, reconciliation findings and operator decisions.
- Document Storage remains the sole owner of object bytes, provider credentials, encryption, object versioning and storage-specific operations.
- Reconciliation consumes a provider-neutral, tenant-scoped inventory/metadata contract. It must not add S3/RustFS SDK dependencies to the domain or application modules.
- Iket is not involved in artifact reconciliation.
- Tenant identity and actor identity come only from trusted execution context. Neither is accepted from a request body or storage object metadata.

Before implementing an inventory adapter, verify that the shared Document Storage public contract can enumerate a bounded tenant-owned namespace and return immutable object identity, digest, size, content type, modification time and a continuation cursor. If it cannot, add that capability to Document Storage through its own public contract first; do not bypass it with direct bucket access.

## 3. Reconciliation modes

### 3.1 Registry-to-storage verification

For each tenant-scoped lifecycle row, compare the catalog's immutable reference and expected SHA-256 with storage metadata.

Produce findings for:
- OBJECT_MISSING: catalog row exists but the object is absent;
- DIGEST_MISMATCH: object digest differs from the catalog digest;
- METADATA_MISMATCH: immutable size/content metadata differs where the catalog has an authoritative value;
- VERIFIED: object identity and expected metadata match.

A missing or mismatched object is an integrity incident. Never rewrite the catalog digest to match storage.

### 3.2 Storage-to-registry discovery

Enumerate only the configured API Catalog namespace for the trusted tenant. Compare each object identity with the catalog registry.

Produce UNREGISTERED_OBJECT findings for objects that have no registry entry. These may be incomplete uploads, failed registrations, delayed writes or objects owned by an in-flight workflow. They are not automatically abandoned.

Do not enumerate a whole shared bucket and filter tenant names in application code. The storage adapter must enforce the tenant namespace at the boundary.

## 4. Safety invariants

1. M5l is read-only with respect to object bytes and artifact lifecycle rows.
2. No finding automatically changes REGISTERED, PUBLISHED, ABANDONED, DELETE_PENDING or DELETED state.
3. No object is deleted, overwritten, moved, or assigned a new digest by reconciliation.
4. PUBLISHED, DELETED, legal-held and actively leased artifacts remain protected; findings do not bypass existing lifecycle guards.
5. Every scan is tenant-scoped and authorization-checked.
6. A scan uses bounded pages, explicit timeouts, maximum object counts and a resumable opaque cursor.
7. Re-running the same scan window is idempotent. Finding identity is derived from tenant, object identity, finding type and the scan generation/observation window.
8. Findings preserve observed and expected values without storing object bytes, credentials, signed URLs or sensitive document content.
9. A partial or failed scan is never reported as complete. Persist scan status, last successful cursor and bounded failure code.
10. Storage inventory is eventually consistent unless the provider contract explicitly guarantees stronger semantics. A single observation cannot authorize deletion.

## 5. Persistence model

Add a tenant-isolated reconciliation run and finding ledger in the PostgreSQL adapter.

### Reconciliation run

Record:
- run ID and provider tenant;
- scan mode (REGISTRY_TO_STORAGE, STORAGE_TO_REGISTRY, or FULL);
- state (RUNNING, COMPLETED, PARTIAL, FAILED, CANCELLED);
- started/completed timestamps;
- opaque continuation cursor (encrypted or protected if provider cursors are sensitive);
- pages and objects inspected;
- bounded failure code;
- actor reference and correlation ID.

### Finding

Record:
- tenant and run ID;
- finding type;
- product/version when a catalog row exists;
- immutable artifact reference and expected digest when known;
- observed digest, size, content type and last-modified time when available;
- first-seen and last-seen timestamps;
- observation count;
- resolution state (OPEN, ACKNOWLEDGED, RESOLVED, FALSE_POSITIVE);
- resolution actor, reason and timestamp.

Finding observations are append-only or revisioned; operator resolution must not erase the original evidence. Apply forced PostgreSQL RLS and tenant-scoped foreign keys. Add indexes for tenant, open state, type and last-seen time.

Do not persist raw provider responses or full object metadata blobs. Persist only the allowlisted fields above.

## 6. Application contracts

Introduce application ports for:
- bounded tenant-scoped storage inventory;
- object metadata lookup by immutable reference;
- reconciliation run/finding persistence;
- trusted tenant/actor context and authorization (reuse existing ports).

Expose commands/queries for:
- start a reconciliation run;
- resume a run using its persisted cursor;
- inspect run status;
- list findings with filters and pagination;
- acknowledge, resolve or mark a finding as a false positive with an attributable reason.

Starting and resuming scans must be idempotent. Concurrent runs for the same tenant and scan mode should be bounded or deduplicated; do not use a process-local lock as the correctness mechanism.

## 7. Operational behavior

- Run on demand first; scheduled execution is a later hosting decision.
- Use bounded concurrency and per-tenant fairness.
- Respect storage provider throttling and retry hints.
- Distinguish transient provider failures from permanent integrity findings.
- Emit metrics for runs, pages, objects inspected, findings by type, scan duration, cursor age and failures.
- Do not put tenant IDs, object references, credentials or signed URLs in metric labels.
- Keep audit history for operator decisions.
- Expose readiness separately from liveness; a storage outage must not make the whole developer platform appear irrecoverably dead.

## 8. Acceptance criteria

- [ ] Document Storage inventory and metadata contracts are inspected; any missing contract is implemented in Document Storage before adapter work.
- [ ] Domain/application code has no storage-vendor dependencies.
- [ ] All reads are tenant-scoped and use trusted execution context.
- [ ] Registry-to-storage checks detect missing objects and digest/metadata mismatch.
- [ ] Storage-to-registry discovery is restricted to the tenant's API Catalog namespace.
- [ ] Runs are bounded, resumable, idempotent and distinguish partial from complete results.
- [ ] Findings are durable, tenant-isolated and preserve first/last observation evidence.
- [ ] Operator decisions require an authenticated attributable actor and reason.
- [ ] Reconciliation cannot mutate lifecycle state or delete/overwrite objects.
- [ ] PostgreSQL Testcontainers cover RLS, cursor resume, duplicate observations, partial scans, concurrent runs and operator resolution.
- [ ] Contract tests cover provider pagination, missing objects, throttling and eventual-consistency behavior.
- [ ] CI verifies the relevant Developer Platform reactor and repository checks.

## 9. Explicitly deferred

M5l does not:
- automatically mark registered artifacts abandoned;
- automatically delete unregistered objects;
- infer orphan status from object age;
- alter retention or legal-hold policy;
- replace Document Storage lifecycle/versioning;
- introduce a storage vendor SDK into the catalog domain;
- introduce scheduled workers before on-demand reconciliation is proven.

A later milestone may define a separately authorized quarantine and deletion workflow for confirmed unregistered objects. That workflow must include a grace period, repeated observations, operator policy, legal-hold checks, a durable approval/audit trail and the same lease fencing guarantees as M5i/M5k.
