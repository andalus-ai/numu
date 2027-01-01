# Event Delivery Topology

- **Status:** active architecture contract; implementation is incremental.
- **Owner:** Numou Core Event foundation.
- **Scope:** transport-neutral event contracts and composition for standalone, modular-monolith, and distributed deployments.

## Decision

Numou business-event contracts are deployment-neutral. Domain and application code depend on `EventPublisherPort` and `EventSubscriberPort`, not on Kafka, a network protocol, CDI messaging, or an in-memory implementation.

| Deployment | Default delivery | Required composition |
|---|---|---|
| Standalone | In-memory | One `InMemoryEventBusAdapter` shared by publisher and subscriber ports |
| Modular monolith | In-memory | One shared bus per application/event-bus scope |
| Microservices | Distributed | Explicit configured publisher and subscriber adapters; Kafka is the current optional built-in adapter |
| Multi-tenant SaaS | Distributed by default | Explicit transport, tenant-aware partition/routing and authorization configuration |

A host may deliberately choose another topology, but it must do so explicitly at its composition root. Distributed mode must fail closed when transport adapters are absent; it must never silently fall back to in-memory delivery.

## Local event bus contract

1. The in-memory adapter implements both publisher and subscriber ports.
2. One shared instance connects publishers to subscribers. Use `DualModeEventFactory.createInMemoryPorts()` or explicitly assign one adapter instance to both ports.
3. Batch publication preserves list order.
4. Matching handlers run sequentially in subscription order (exact event type before wildcard).
5. Handler failures propagate and fail publication. They are never swallowed as successful delivery.
6. Subscription registration/removal is safe under concurrent access. Concurrent publish calls are independent; the adapter does not promise a global total order.
7. It is process-local and non-durable: no persistence, outbox, replay, crash recovery, or delivery to another process is implied.

The local adapter is appropriate when in-process best-effort delivery is acceptable. A successful local publish means all currently matched handlers completed successfully in that process; it does not mean the event has been durably recorded.

## Distributed delivery contract

Microservices require configured transport adapters. The Kafka module is optional and must not be pulled into standalone or modular-monolith applications. The composition root supplies publisher and subscriber implementations, a versioned serializer, reviewed event-type registrations, broker security, retry limits, dead-letter routing and operational monitoring.

For business mutations that must atomically produce an event, use a transactional outbox (or equivalent durable handoff) in the same transaction as the mutation. Broker acknowledgement and consumer inbox/idempotency boundaries must be explicit. Delivery is normally at-least-once; do not claim exactly-once business effects.

The current Kafka serializer uses a version-aware allow-list in its adapter package. The separate Reliability JSON serializer has a different legacy wire format and registry. They must not be interchanged or activated together by accident. A canonical shared registry and an explicit compatibility/migration plan for persisted outbox payloads remain follow-up work; do not silently rewrite existing rows or wire formats.

## Architecture boundaries

- Event domain owns `BusinessEvent`, `EventEnvelope`, event identity and metadata.
- Event application owns translation and dispatch use cases.
- Event SPI owns transport-neutral publisher, subscriber, serializer and store contracts.
- Event adapters own process-local or external transport mechanics.
- Reliability owns durable delivery guarantees such as outbox/inbox, leases and retry/replay primitives; business capabilities own their transaction and business idempotency decisions.
- A bounded context publishes only reviewed public business-event contracts. Private domain events remain private unless translated intentionally.

## Verification expectations

The in-memory adapter must prove shared-port composition, deterministic batch/handler ordering, failure propagation, subscription lifecycle and topology selection with unit tests. Distributed adapters additionally require broker integration tests, serializer compatibility tests, tenant routing/security tests, retry/DLQ tests and clean restart/recovery tests appropriate to the claimed guarantees.
