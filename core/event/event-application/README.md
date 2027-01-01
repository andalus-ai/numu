# Controlled dead-letter replay

The shared event application provides `DeadLetterReplayService` as an
application-level use case. It is intentionally not an HTTP endpoint and does
not assume a broker or persistence vendor.

Composition requires four ports:

- `DeadLetterReplayAuthorizationPort`: authorize actor + tenant + DLQ record.
- `DeadLetterReplayStorePort`: atomically audit and acquire a fenced replay
  lease, report already-completed/in-progress claims, and persist completion or
  failure. Implementations must retain attempt history and reject stale claim
  tokens.
- `EventSerializerPort`: deserialize the original versioned event envelope.
- `EventPublisherPort`: republish the original envelope.

The command must be built from a trusted dead-letter reader/inspection adapter.
Do not accept arbitrary payloads from a public request body. The service checks
that the serialized event type matches the broker event-type header and that
the envelope tenant matches the authorized tenant. It never creates a new
event ID or rewrites original metadata. The operator actor and reason are
recorded separately in the replay audit request.

A replay is at-least-once. If publication succeeds but audit completion fails,
the store lease remains in progress until its lease/recovery policy resolves
the ambiguous outcome. Consumers must retain inbox/idempotency protection
using the original event ID. A store implementation must make
`beginReplay` atomic per (tenant, DLQ record ID), and `completeReplay` /
`failReplay` must be fenced by the claim token. A failed attempt may be
explicitly retried, but completed records are immutable.

A PostgreSQL-backed `DeadLetterReplayStorePort` adapter is provided in
`event-adapter-postgres`, including tenant-bound leases and append-only audit.
This module does not supply an authenticated operator endpoint or a trusted
Kafka DLQ reader/capture adapter. Those composition boundaries must be provided
by the host application before replay is enabled in production.


## Deployment-neutral event dispatch

`EventDispatchService` depends only on the event publisher port. The host composition
selects the adapter: use one shared `InMemoryEventBusAdapter` instance for standalone
and modular-monolith deployments, or inject a configured distributed publisher for
microservices. Do not make the application service choose a broker or create transport
clients. The in-memory adapter is non-durable; use a transactionally coordinated outbox
when a domain mutation and eventual event delivery must survive process failure. See
[Event adapter topology](../event-adapter/README.md) for composition and delivery details.
