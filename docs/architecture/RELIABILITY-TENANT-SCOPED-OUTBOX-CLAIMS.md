# Tenant-Scoped Reliability Outbox Claims

## Decision

The shared Reliability outbox supports two deliberately different claim scopes:

- **Tenant worker** — claims only rows whose `tenant_id` equals the configured tenant UUID. The tenant predicate is applied inside the PostgreSQL candidate-selection statement, before row locking and lease acquisition.
- **Privileged platform worker** — uses the existing unscoped claim operation and may claim rows across tenants, including platform rows with a null tenant. This is a platform-level capability, not a tenant worker.

The unscoped API remains available for compatibility and platform operations. It must not be exposed to tenant-facing application code or selected implicitly by the scheduled worker.

## Scheduled worker configuration

The scheduler now defaults to `disabled`. A deployment must select its scope explicitly.

### Tenant worker

Run one worker deployment per tenant scope (or an equivalent isolated worker process):

```properties
numou.outbox.relay.mode=tenant
numou.outbox.relay.tenant-id=<tenant-uuid>
```

The tenant UUID must come from trusted deployment configuration, not an HTTP header, message payload, or caller-controlled request field. The scheduler invokes `OutboxRelayPort.runOnce(tenantId)`, which calls `OutboxStorePort.nextDue(tenantId, limit)`.

### Privileged global worker

Only a separately authorized platform worker may use the global claim path:

```properties
numou.outbox.relay.mode=global
numou.outbox.relay.allow-global=true
```

The second property is an explicit opt-in guard and defaults to false. Restrict this configuration and the worker's database/broker credentials to platform operators. A global worker must preserve tenant metadata in every published envelope and use approved routing; consumers must still enforce tenant authorization.

### Disabled

If no mode is configured, the scheduler does not claim or publish events:

```properties
numou.outbox.relay.mode=disabled
```

This fail-closed default prevents a newly composed service from accidentally starting a cross-tenant worker.

## Persistence and concurrency guarantees

- Tenant filtering is part of the same `SELECT ... FOR UPDATE SKIP LOCKED` candidate query used to acquire the lease.
- Lease tokens continue to fence acknowledgements and retry updates. A stale worker cannot overwrite a newer claim.
- Tenant-scoped workers cannot claim rows for another tenant or null-tenant platform rows.
- The existing global claim query is intentionally unfiltered and must be treated as privileged.
- Tenant scope is immutable for a worker process. Do not change the configured tenant while a relay pass is running.

## Verification

The Reliability test suite covers:
- the in-memory store and application relay selecting only the requested tenant;
- PostgreSQL integration proving tenant B cannot claim a pending row owned by tenant A;
- existing competing-worker lease acquisition and stale-token fencing.

These tests establish claim isolation, not complete end-to-end authorization. Production rollout must additionally verify database credentials, broker topic/partition routing, consumer tenant enforcement, and the shared outbox append's transaction participation with the originating aggregate write.

## Operational follow-up

Pending/dead-letter counts and oldest-pending-age queries are currently global aggregates. Treat them as platform operational metrics; do not expose them as tenant-specific values until tenant-filtered metric/query contracts are added. A later operational API should accept a trusted tenant scope and apply the same tenant predicate.
