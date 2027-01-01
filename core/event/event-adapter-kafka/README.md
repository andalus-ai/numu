# Numou Kafka event adapter

This is an optional infrastructure adapter for the shared event publisher and subscriber ports. Read the [Event Foundation composition guide](../README.md) and [Event Delivery Topology](../../../docs/architecture/EVENT-DELIVERY-TOPOLOGY.md) before selecting it. Kafka is for explicitly configured distributed deployments; standalone and modular-monolith deployments default to the in-memory adapter and must not acquire this module as a dependency.
It is deliberately a separate Maven module so in-memory and non-Kafka deployments do not
acquire a Kafka runtime dependency.

## Runtime configuration

Add `numou-event-adapter-kafka` to the application that selects distributed Kafka delivery.

Outgoing channel:

```properties
mp.messaging.outgoing.numou-events.connector=smallrye-kafka
mp.messaging.outgoing.numou-events.value.serializer=org.apache.kafka.common.serialization.StringSerializer
mp.messaging.outgoing.numou-events.key.serializer=org.apache.kafka.common.serialization.StringSerializer
mp.messaging.outgoing.numou-events.acks=all
mp.messaging.outgoing.numou-events.enable.idempotence=true
mp.messaging.outgoing.numou-events.max.in.flight.requests.per.connection=5
mp.messaging.outgoing.numou-events.delivery.timeout.ms=120000
kafka.bootstrap.servers=${KAFKA_BOOTSTRAP_SERVERS}
numou.events.kafka.topic-prefix=numou.events.
```

Incoming channel:

```properties
mp.messaging.incoming.numou-events-in.connector=smallrye-kafka
mp.messaging.incoming.numou-events-in.topic=numou\\.events\\..+
mp.messaging.incoming.numou-events-in.pattern=true
mp.messaging.incoming.numou-events-in.value.deserializer=org.apache.kafka.common.serialization.StringDeserializer
mp.messaging.incoming.numou-events-in.key.deserializer=org.apache.kafka.common.serialization.StringDeserializer
mp.messaging.incoming.numou-events-in.group.id=${NUMOU_EVENTS_CONSUMER_GROUP}
mp.messaging.incoming.numou-events-in.enable.auto.commit=false
mp.messaging.incoming.numou-events-in.auto.offset.reset=earliest
```

Use a stable, application-specific consumer group. The topic expression must match the
publisher prefix and event-type suffixes. With `pattern=true`, `topic` is interpreted as
a regular expression; do not also configure `topics`.

The application must provide exactly one CDI `EventSerializerPort` implementation and
an explicit, versioned event-type registry. The canonical registry contract lives in
`event-spi`; `event-application` provides `VersionedEventTypeRegistry` for exact
`(eventType, EventVersion)` allow-list registration. Register only concrete, reviewed
payload classes. The adapter does not infer payload classes from wire data. The former
Kafka-package registry interface is deprecated and remains only as a compatibility alias.

## Delivery semantics

- Events are routed to `<topic-prefix><eventType>`.
- Tenant-scoped events use tenant ID as the Kafka record key; platform events use
  participant ID and then event ID as a stable fallback.
- Event ID, event type, envelope version and available tenant/participant/actor/time/
  correlation/causation/trace metadata are emitted as Kafka headers.
- Publisher completion waits for connector acknowledgement. Batch publishing is sequential.
- Consumer handlers for one event type run sequentially. The record is acked only after
  every matching handler succeeds; malformed or unhandled records fail closed.
- Handler failures nack the record. Configure finite retry limits and dead-letter routing
  in the consuming application; this transport adapter does not invent a retry policy.
- Delivery is at-least-once. Consumers must be idempotent and use the shared inbox or an
  equivalent business idempotency boundary. Inbox markers and business writes should
  share one transaction.

## Verification boundaries

`KafkaEventPublisherBrokerTest` uses Testcontainers to verify publisher topic, key, payload,
and contract headers against a real Kafka broker.

`KafkaEventSubscriberAdapterTest` verifies manual ack/nack behavior, sequential handler
execution, malformed-record rejection, and safe handling of an ack failure with controlled
message metadata. It simulates a second delivery to verify handler retryability.

`KafkaConsumerConnectorTest` runs the Quarkus incoming connector against a Testcontainers
Kafka broker. It verifies real record consumption/handler dispatch, full event-envelope metadata
preservation (tenant, participant, actor, correlation and trace context), delivery to two
independent consumer groups, connector-managed dead-letter routing for malformed payloads, bounded application-handler retry success, and dead-letter routing after retry exhaustion.
Its offset-recovery case uses Kafka consumers with a stable group ID against the same real broker:
it simulates a process stop before commit, verifies redelivery after restart, commits the offset,
and verifies a subsequent restart does not replay the committed record. This isolates broker
consumer-group offset semantics; it does not claim that a Quarkus process restart itself was
orchestrated or that handler side effects and Kafka offsets are one atomic transaction. It does not
claim exactly-once delivery or prove application-level retry policy; deployments must select
bounded retry and DLQ settings that match their operational requirements.

Run the module tests from `core/framework`:

```bash
mvn -pl event/event-adapter-kafka -am test
```

Do not enable POS distributed dispatch in production until a deployment supplies its
production serializer, registers all event contracts, and verifies its broker, security,
retry, and dead-letter configuration end to end.


## Dead-letter operations and recovery boundary

The broker acceptance test checks that a malformed record routed to the configured
DLQ retains its original source topic, partition, offset, failure reason/cause, and
Numou event-type header. This provides diagnostic context and a stable source-record
reference for operational triage.

A production replay command must be implemented by the consuming application behind
its tenant-scoped authorization and audit boundary. It must validate the event
contract, preserve the original event ID and envelope metadata, record actor/reason,
prevent concurrent duplicate replay, and rely on the application's inbox/idempotency
boundary for at-least-once redelivery. Do not publish arbitrary DLQ payloads through
an unauthenticated endpoint or treat a Kafka source offset as a business idempotency
key. The shared transport adapter intentionally does not expose an administrative
replay API.


## Controlled dead-letter replay

The shared event application now contains a transport-neutral replay use case.
See [event-application controlled replay](../event-application/README.md) for
the authorization, durable claim/audit, tenant validation and at-least-once
delivery contract. Kafka only supplies the dead-letter record to a trusted
application adapter; it does not expose an administrative replay endpoint.
