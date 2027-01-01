# Numou Event adapters

The Event adapters implement the transport-neutral contracts in `event-spi`.
Applications select and compose an adapter at the deployment composition root;
domain and application code must not depend on a broker-specific adapter.

## Deployment topology

| Deployment | Default adapter | Semantics |
|---|---|---|
| Standalone | `InMemoryEventBusAdapter` | Same-process dispatch; no broker or external service required |
| Modular monolith | `InMemoryEventBusAdapter` | Shared in-process bus across composed modules |
| Microservices | Explicit distributed adapter, such as `numou-event-adapter-kafka` | Broker-backed transport between independently deployed services |

The in-memory adapter is a first-class default for standalone and modular-monolith
applications. It supports publication and subscription through the same
`EventPublisherPort` and `EventSubscriberPort` used by distributed adapters.
Use `DualModeEventFactory.createPorts(IN_MEMORY, null, null)` at the composition
root to obtain a publisher/subscriber pair backed by one shared bus. Alternatively,
create one `InMemoryEventBusAdapter` and inject that same instance as both ports.
Do not call separate convenience factories that create independent in-memory buses:
separate instances create separate event domains and will not deliver across them.

Example:

```java
var ports = DualModeEventFactory.createPorts(
        DualModeEventFactory.EventDeliveryMode.IN_MEMORY, null, null);
EventPublisherPort publisher = ports.publisher();
EventSubscriberPort subscriber = ports.subscriber();
```

## In-memory delivery contract

- Matching exact event-type subscriptions are invoked in registration order,
  followed by wildcard (`*`) subscriptions in their registration order.
- Handlers for one event are invoked sequentially. A failed handler fails the
  publication and later handlers for that event are not invoked.
- `publishAll` processes envelopes sequentially and stops on the first failure.
- Subscription handles allow explicit unsubscription; `clear` is intended for
  lifecycle shutdown and isolated tests.
- The bus is process-local and non-durable. It does not persist events, retry
  after process failure, coordinate multiple instances, or provide cross-process
  delivery. Do not use it as a substitute for an outbox when durable side effects
  are required.

## Distributed delivery

Microservices must select a real configured transport adapter. The Core event
factory deliberately fails closed when distributed transport is missing; it
must never silently fall back to in-memory delivery. See
[Kafka adapter configuration and delivery semantics](../event-adapter-kafka/README.md).

Both topologies use the same event envelope and publisher/subscriber ports.
Transport selection is an infrastructure composition decision, not a domain
model fork.

## Build and tests

Run the adapter module from the Core reactor:

```bash
mvn -pl event/event-adapter -am test
```

The tests cover in-process dispatch, ordering, failure propagation and topology
selection. This command must be run in a clean checkout with the repository's
supported JDK and Maven configuration before claiming validation.
