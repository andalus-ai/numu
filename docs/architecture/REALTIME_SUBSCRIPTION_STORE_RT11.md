# Realtime Subscription Store Foundation — RT-11

## Status

RT-11 introduces the first Numou Core storage contract for tenant-qualified
realtime stream sequencing and bounded replay, plus a process-local adapter for
standalone and modular-monolith composition.

This is a foundation milestone, not production RT-09 backend conformance. The
in-memory adapter is volatile and does not provide cross-process coordination,
durable transactions, retention scheduling, or replay-to-live buffering.

## Findings that informed the boundary

The existing Core event infrastructure already contains:

- `EventPublisherPort` and `EventSubscriberPort` for event delivery;
- `InMemoryEventBusAdapter` for same-JVM standalone/modular-monolith delivery;
- `KafkaEventPublisherAdapter` for distributed publication;
- `EventStorePort` with aggregate and global-position replay methods;
- Core Reliability's `JdbcOutboxAppendPort` and PostgreSQL outbox implementation.

These contracts solve related but different problems. The in-memory bus is
ephemeral fan-out. The transactional outbox is a delivery mechanism. The
existing event-store API exposes global replay positions but does not define a
tenant-and-stream-scoped subscription cursor, a retention-aware recovery
result, or a fixed replay high-water page contract. The RT-09 server contract
must not be implemented by treating outbox row IDs or broker offsets as
subscription sequence numbers.

## Ownership

The new types live in the existing Core Event modules:

- `event-domain`: immutable stream key, position, entry, replay request and
  replay batch types;
- `event-spi`: `RealtimeEventStreamStorePort`;
- `event-adapter`: `InMemoryRealtimeEventStreamStore`.

No new Maven module or broker dependency is introduced. No business capability
owns a second generic event log.

## Contract semantics

### Stream identity and sequence

A stream is identified by tenant UUID plus a stable logical stream key.
Sequence numbers start at one and increase contiguously within that stream.
Different tenant/stream keys have independent sequence spaces. An append whose
envelope tenant differs from the stream tenant is rejected.

The stream key is a storage partition identifier, not a user-controlled
authorization decision. The application/server boundary must authorize the
authenticated principal and requested selector before calling the store.

### Resume cursor

Replay requests carry an authenticated principal identifier, a committed
sequence, an optional opaque cursor, and a bounded page size. Cursor validation
binds the token to the stream, principal and exact sequence. A mismatched,
unknown or cross-principal cursor returns `CURSOR_INVALID`.

The principal identifier is supplied by the trusted server boundary. It must
never be copied from an untrusted request body and is not itself proof of
authorization.

### Stable replay high-water mark

The first replay page captures the current stream head as its high-water mark.
Every subsequent page must carry that same high-water mark. New events appended
after the first page do not extend the historical replay window. A page reports
its replayed-through position and whether the captured high-water mark has been
reached. The server may emit the RT-09 replay-complete barrier only after the
last page is complete.

If a supplied, previously issued cursor points into pruned history, the store
returns `CURSOR_EXPIRED`. If a raw sequence position falls before retained
history without a cursor, it returns `RETENTION_GAP`. An invalid future
position returns `POSITION_INVALID`. Neither condition silently degrades to
live-only replay.

### Replay-to-live handoff remains a coordinator responsibility

The store API captures and pages a finite replay window. It does not itself
register a live buffer or deliver live events. A server coordinator must
register buffering before the first replay page, retain events arriving during
replay, emit the replay-complete barrier at the captured high-water mark, and
then drain buffered events in sequence order. This is intentionally not
claimed as implemented by the in-memory store.

## In-memory adapter limitations

`InMemoryRealtimeEventStreamStore` is suitable for deterministic tests and
single-process deployments that explicitly accept volatile stream history.
It provides process-local sequence assignment, bounded replay pages, retention
floor behavior, and principal/stream/sequence-bound opaque cursors.

It does not provide:

- persistence across restart or process replacement;
- atomic append with a separate business-state transaction;
- multi-instance sequence coordination;
- cryptographic or durable cursor verification;
- cross-process retention or replay/live buffering;
- production authorization or tenant membership checks.

The adapter must not be selected for a production deployment that requires
durable resume. The existing in-memory event bus remains a separate delivery
adapter; this store does not change its fire-and-forget delivery semantics.

## Next production gates

1. Add a durable PostgreSQL implementation with tenant-qualified stream-head
   locking and append in the same transaction as the producing business state
   (or a documented transactional bridge).
2. Persist cursor claims or use authenticated, versioned cursor tokens whose
   scope includes tenant, principal, stream and sequence; validate them before
   exposing retention metadata.
3. Add retention policy and concurrent append/replay/prune integration tests
   against PostgreSQL.
4. Implement the server coordinator that registers live buffering before
   replay and proves the replay-to-live handoff under concurrent publication.
5. Build a Numou backend adapter for Alhambra's RT-10 suite and run it against
   the actual persistence and authenticated subscription path.
6. Keep RT-09 resume disabled in hosts until those gates and the shared
   conformance suite pass.

## Verification

The PR adds unit tests for independent stream sequence spaces, tenant
validation, fixed-high-water pagination, cursor principal/sequence binding,
retention gaps, and empty stream heads. Run the focused event adapter reactor:

```bash
mvn -f core/pom.xml -pl event/event-adapter -am test
```

A successful unit test run does not establish durable backend conformance.
