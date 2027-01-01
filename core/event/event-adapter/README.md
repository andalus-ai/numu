# In-memory event adapter

This module provides `InMemoryEventBusAdapter`, a process-local implementation of both `EventPublisherPort` and `EventSubscriberPort`. It is the default event transport for standalone and modular-monolith deployments.

## Required composition

Create exactly one bus instance per local event-bus scope and expose that same instance as both ports. Prefer the paired factory method:

```java
var ports = DualModeEventFactory.createInMemoryPorts();
```

Do not call separate publisher and subscriber factory methods for local mode: each would create a different bus and published events would not reach those subscriptions. Those legacy single-port factory methods are deprecated.

## Semantics and limitations

- Batch events and handlers for an event are invoked sequentially.
- Exact event-type handlers precede wildcard handlers; each group preserves registration order.
- Handler failures propagate to the publisher; they are not logged-and-dropped.
- The adapter is process-local and non-durable. It has no persistence, outbox, replay, crash recovery, or cross-process delivery.
- Concurrent calls to publish are independent; no global total ordering is promised.

For delivery that must survive process failure or cross service boundaries, compose a durable outbox with a configured distributed transport. See [Event Foundation](../README.md) and [Event Delivery Topology](../../../docs/architecture/EVENT-DELIVERY-TOPOLOGY.md).
