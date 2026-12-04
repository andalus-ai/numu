# M0-L — Trusted Kafka dead-letter capture

## Scope

M0-L adds the first durable capture boundary for broker dead-letter records. It does not add an HTTP operator endpoint or automatically subscribe every host application to a DLQ topic.

## Capture contract

- Kafka hosts explicitly invoke `KafkaDeadLetterCaptureAdapter` from their configured DLQ reader.
- The host passes its configured `numou.events.kafka.cluster-id` value to the adapter constructor; cluster identity is configuration, not guessed from broker metadata. The adapter is a plain opt-in object, not a CDI bean, so hosts that do not use capture do not acquire a new startup dependency.
- Original source coordinates come from the connector's `dead-letter-topic`, `dead-letter-partition`, and `dead-letter-offset` headers.
- Tenant and event type come from preserved original `numou-tenant-id` and `numou-event-type` headers. Missing or malformed tenant metadata fails closed.
- The stable capture ID is SHA-256 over cluster ID, original topic, partition, and offset. It is independent of the DLQ topic's own offset.
- The PostgreSQL adapter stores the original payload and failure metadata separately from replay leases. Repeated identical captures are idempotent; reuse of an identity with a different tenant, source or payload fails closed.
- Lookup is tenant-scoped. A host exposing inspection must still authorize the actor before calling the store.

## Operational constraints

The host owns the Kafka DLQ subscription, offset commit policy, and retry behavior. This adapter intentionally has no `@Incoming` annotation, so adding the optional Kafka artifact does not silently create a consumer group or require every host to configure a DLQ channel.

## Verification

The PostgreSQL capture table is introduced by Flyway migration V105. Integration tests and a dedicated Kafka-to-PostgreSQL acceptance workflow are follow-up hardening; this milestone does not claim end-to-end broker verification.
