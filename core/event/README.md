# Numou Core Event

Core Event owns provider-neutral event contracts and infrastructure adapters.
It is not a business event catalog and does not replace a capability's domain
lifecycle or transactional outbox.

## Modules

| Module | Responsibility |
|---|---|
| `event-domain` | Business event envelope and transport-neutral stream/replay value types |
| `event-spi` | Publisher, subscriber, event-store and realtime stream-store ports |
| `event-application` | Event use cases and orchestration |
| `event-adapter` | In-memory event delivery and process-local realtime stream storage |
| `event-adapter-kafka` | Optional Kafka publisher adapter |
| `event-adapter-postgres` | PostgreSQL event infrastructure and dead-letter persistence |
| `event-adapter-rest-quarkus` | REST integration adapter |

## Realtime subscription storage

RT-11 adds `RealtimeEventStreamStorePort` and
`InMemoryRealtimeEventStreamStore`. The store assigns contiguous positive
sequence numbers per tenant-qualified logical stream and pages replay against
a fixed high-water mark. Opaque cursors are bound to the authenticated
principal, stream and sequence.

The in-memory implementation is volatile and single-process only. It is useful
for standalone/modular-monolith tests and explicit ephemeral deployments; it
is not a durable replay backend. It does not implement authorization, durable
retention, or replay-to-live buffering. Do not enable production resume based
on this adapter.

See [RT-11 architecture and production gates](../../docs/architecture/REALTIME_SUBSCRIPTION_STORE_RT11.md).

## Boundaries

- Domain and SPI contracts remain broker- and database-neutral.
- Authentication and authorization must be completed by the server/application
  boundary before the store is called.
- Core Reliability's transactional outbox remains the atomic publication
  mechanism; it is not the subscription replay log.
- A durable adapter must preserve the producing business transaction, tenant
  isolation, contiguous stream sequencing and cursor scope.
- Standalone/modular-monolith and distributed deployments select adapters at
  composition time; do not duplicate business event semantics by topology.
