# Numou Event SPI

The Event SPI module owns transport-neutral ports used by event application
services and infrastructure adapters.

## Core ports

- `EventPublisherPort` and `EventSubscriberPort` define outbound publication
  and inbound subscription without naming a broker.
- `EventSerializerPort` defines envelope serialization/deserialization.
- `EventTypeRegistry` is the application-owned allow-list for concrete
  `BusinessEvent` payload contracts, keyed by exact event type and version.
- `EventStorePort` and dead-letter ports define persistence and operational
  boundaries without selecting a storage vendor.

## Versioned event type registry

Implementations of `EventTypeRegistry` must resolve only explicitly registered
`(eventType, EventVersion)` pairs. They must not load a Java class named by
untrusted wire data. Registration conflicts must fail rather than silently
replace a payload type.

The application module provides `VersionedEventTypeRegistry` as a reusable
thread-safe implementation. The host application owns the actual allow-list and
must register the event contracts it intends to publish or consume.

## Dependency boundary

This module may depend on Event Domain contracts and Foundation application
context, but it must not depend on Kafka, RabbitMQ, HTTP, database drivers,
cloud SDKs, or a particular runtime container.
