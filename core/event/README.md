# Numou Event Foundation

The Event foundation defines transport-neutral business-event contracts and the ports used by application code. It supports two deployment topologies without changing domain event contracts:

- **Standalone / modular monolith:** one process-local `InMemoryEventBusAdapter` instance is composed as both `EventPublisherPort` and `EventSubscriberPort`.
- **Microservices / distributed deployment:** explicitly configured transport adapters implement the same publisher and subscriber ports. Kafka is optional, not a dependency of in-memory deployments.

## Composition

For standalone or modular-monolith applications, use the paired factory API. Publisher and subscriber must share the same bus instance:

```java
var ports = DualModeEventFactory.createPorts(
    DualModeEventFactory.EventDeliveryMode.IN_MEMORY, null, null);
EventPublisherPort publisher = ports.publisher();
EventSubscriberPort subscriber = ports.subscriber();
```

Or explicitly own one adapter instance:

```java
var bus = DualModeEventFactory.createInMemoryBus();
EventPublisherPort publisher = bus;
EventSubscriberPort subscriber = bus;
```

For topology-based selection, resolve the mode and provide both distributed ports. Distributed mode fails closed when either port is missing; it never silently falls back to local delivery. Other transports can implement the same ports; Kafka is the current built-in optional transport.

## In-memory delivery contract

- Batch events and matching handlers are invoked sequentially and deterministically.
- Exact event-type subscriptions run before wildcard (`*`) subscriptions.
- Handler failures fail publication and propagate to the caller; they are not logged and dropped.
- Concurrent registration/removal is supported. Concurrent publish calls are independent; no global total ordering is promised.
- The adapter is process-local and non-durable: no persistence, outbox, replay, crash recovery, cross-process delivery, or exactly-once effects.
- Handlers should be idempotent if an application may later move to at-least-once distributed delivery.

Use in-memory delivery only where process-local best-effort delivery is acceptable. If an event must survive process failure or reach another service, use a transactional outbox and configured durable transport. Event envelopes and application-facing ports remain the same.

## Optional modules

- `event-domain`: versioned business events, envelope and metadata.
- `event-application`: translation and dispatch use cases.
- `event-spi`: publisher, subscriber, serializer and store contracts.
- `event-adapter`: in-memory and transport-neutral composition adapters.
- `event-adapter-kafka`: optional Kafka transport.
- `event-adapter-postgres`: PostgreSQL dead-letter/replay persistence.
- `event-adapter-rest-quarkus`: optional operator HTTP boundary.

The Event Maven reactor is `core/event/pom.xml`; the Core reactor is `core/pom.xml`.
