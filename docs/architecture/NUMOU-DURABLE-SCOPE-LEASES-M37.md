# M37 — Durable Scope Lease Contract and PostgreSQL Adapter

## Ownership

Numou Core owns the generic reliability primitive because it coordinates work across capabilities and does not own any business lifecycle. The implementation extends the existing `core/reliability` reactor; it does not introduce a new repository or duplicate the inbox/outbox lease mechanisms.

## Contract

`LeaseStorePort` supports atomic acquire, renew and release operations. A successful acquisition returns an immutable `LeaseFence` and backend-authoritative expiry. Fencing tokens increase monotonically per scope and are never reset by release or expiry.

Scope keys must be canonical and tenant-qualified using trusted execution context. The lease service is not an authorization boundary. Callers must not accept arbitrary tenant or scope authority from request payloads.

## PostgreSQL guarantees

- Acquisition is one atomic insert/upsert. A live lease cannot be acquired by another owner.
- Reacquisition after expiry or release increments the per-scope fencing token.
- Renewal requires an exact owner, lease ID and fencing token and cannot resurrect an expired lease.
- Release expires only the exact current generation; stale owners cannot release a successor.
- PostgreSQL `clock_timestamp()` is authoritative for acquisition, renewal and release comparisons.
- Lease rows are retained. Deleting a row would reset the fencing sequence and is prohibited.

A lease alone does not protect downstream data. Every protected write must atomically reject a fencing token lower than the resource's accepted generation, in the same transaction as the write. This milestone publishes the shared lease contract and PostgreSQL lease store; it does not retrofit fencing checks into every consumer table or expose an HTTP endpoint.

## Migration and compatibility

Flyway migration V103 adds `platform_scope_lease` without modifying V100–V102. Existing inbox and outbox APIs remain unchanged. The new port is optional and does not make the reliability adapter mandatory for consumers using other backends.

## Verification

`PgScopeLeaseStoreIntegrationTest` uses independent PostgreSQL connections to cover contention, monotonic reacquisition, stale-owner rejection and no lease resurrection. Run the Core reliability reactor's tests with Docker available. CI evidence must be recorded before claiming the adapter is production verified.

## Follow-up gates

1. Add a versioned HTTP/gRPC contract only when a host-facing service boundary is selected; no network route is implied by this port.
2. Add resource-side atomic fencing enforcement for each consumer before claiming stale-writer protection.
3. Add clean-room publication/consumer verification for the Core artifacts.
