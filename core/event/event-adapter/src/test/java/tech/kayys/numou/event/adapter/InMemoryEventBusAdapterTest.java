package tech.kayys.numou.event.adapter;

import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.adapter.inmemory.InMemoryEventBusAdapter;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.identifier.CorrelationId;
import tech.kayys.numou.event.domain.valueobject.EventMetadata;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import tech.kayys.numou.foundation.kernel.deployment.DeploymentTopology;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryEventBusAdapterTest {

    record TestBusinessEvent(
            UUID eventId,
            String orderId,
            double amount,
            Instant occurredAt
    ) implements BusinessEvent {
        @Override
        public String eventType() { return "order.created"; }
        @Override
        public EventVersion eventVersion() { return EventVersion.of(1, 0); }
    }

    @Test
    void shouldPublishAndReceiveEventInMemory() {
        InMemoryEventBusAdapter bus = new InMemoryEventBusAdapter();
        AtomicBoolean received = new AtomicBoolean(false);
        List<String> orderIds = new ArrayList<>();

        bus.subscribe("order.created", envelope -> {
            received.set(true);
            TestBusinessEvent evt = (TestBusinessEvent) envelope.payload();
            orderIds.add(evt.orderId());
            return Uni.createFrom().voidItem();
        });

        EventMetadata meta = EventMetadata.of(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "cashier-1",
                CorrelationId.generate()
        );
        EventEnvelope<TestBusinessEvent> envelope = EventEnvelope.of(
                meta,
                new TestBusinessEvent(UUID.randomUUID(), "ORD-101", 50.0, Instant.now())
        );

        bus.publish(envelope).await().atMost(Duration.ofSeconds(5));

        assertThat(received.get()).isTrue();
        assertThat(orderIds).containsExactly("ORD-101");
    }

    @Test
    void shouldDispatchHandlersSequentiallyAndStopAfterFailure() {
        InMemoryEventBusAdapter bus = new InMemoryEventBusAdapter();
        List<String> calls = new ArrayList<>();
        bus.subscribe("order.created", envelope -> {
            calls.add("first");
            return Uni.createFrom().voidItem();
        });
        bus.subscribe("order.created", envelope -> {
            calls.add("second");
            return Uni.createFrom().failure(new IllegalStateException("handler failed"));
        });
        bus.subscribe("order.created", envelope -> {
            calls.add("third");
            return Uni.createFrom().voidItem();
        });

        EventEnvelope<TestBusinessEvent> envelope = EventEnvelope.of(
                EventMetadata.of(UUID.randomUUID(), UUID.randomUUID(), "test", CorrelationId.generate()),
                new TestBusinessEvent(UUID.randomUUID(), "ORD-102", 10.0, Instant.now()));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> bus.publish(envelope).await().atMost(Duration.ofSeconds(5)))
                .hasRootCauseMessage("handler failed");
        assertThat(calls).containsExactly("first", "second");
    }

    @Test
    void shouldPropagateSynchronousHandlerExceptions() {
        InMemoryEventBusAdapter bus = new InMemoryEventBusAdapter();
        bus.subscribe("order.created", envelope -> {
            throw new IllegalStateException("synchronous failure");
        });
        EventEnvelope<TestBusinessEvent> envelope = EventEnvelope.of(
                EventMetadata.of(UUID.randomUUID(), UUID.randomUUID(), "test", CorrelationId.generate()),
                new TestBusinessEvent(UUID.randomUUID(), "ORD-103", 10.0, Instant.now()));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> bus.publish(envelope).await().atMost(Duration.ofSeconds(5)))
                .hasRootCauseMessage("synchronous failure");
    }

    @Test
    void shouldPublishBatchInOrder() {
        InMemoryEventBusAdapter bus = new InMemoryEventBusAdapter();
        List<String> received = new ArrayList<>();
        bus.subscribe("order.created", envelope -> {
            received.add(((TestBusinessEvent) envelope.payload()).orderId());
            return Uni.createFrom().voidItem();
        });
        EventMetadata metadata = EventMetadata.of(
                UUID.randomUUID(), UUID.randomUUID(), "test", CorrelationId.generate());
        List<EventEnvelope<? extends BusinessEvent>> batch = List.of(
                EventEnvelope.of(metadata,
                        new TestBusinessEvent(UUID.randomUUID(), "ORD-201", 1.0, Instant.now())),
                EventEnvelope.of(metadata,
                        new TestBusinessEvent(UUID.randomUUID(), "ORD-202", 2.0, Instant.now())));

        bus.publishAll(batch).await().atMost(Duration.ofSeconds(5));

        assertThat(received).containsExactly("ORD-201", "ORD-202");
    }

    @Test
    void shouldComposeSharedPublisherAndSubscriberForInMemoryMode() {
        DualModeEventFactory.EventPorts ports = DualModeEventFactory.createPorts(
                DualModeEventFactory.EventDeliveryMode.IN_MEMORY, null, null);
        AtomicBoolean received = new AtomicBoolean(false);
        ports.subscriber().subscribe("order.created", envelope -> {
            received.set(true);
            return Uni.createFrom().voidItem();
        });

        EventEnvelope<TestBusinessEvent> envelope = EventEnvelope.of(
                EventMetadata.of(UUID.randomUUID(), UUID.randomUUID(), "test", CorrelationId.generate()),
                new TestBusinessEvent(UUID.randomUUID(), "ORD-301", 3.0, Instant.now()));
        ports.publisher().publish(envelope).await().atMost(Duration.ofSeconds(5));

        assertThat(received).isTrue();
        assertThat(ports.publisher()).isSameAs(ports.subscriber());
    }

    @Test
    void shouldResolveDualModeFactoryCorrectly() {
        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.STANDALONE))
                .isEqualTo(DualModeEventFactory.EventDeliveryMode.IN_MEMORY);

        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.MODULAR_MONOLITH))
                .isEqualTo(DualModeEventFactory.EventDeliveryMode.IN_MEMORY);

        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.MICROSERVICE))
                .isEqualTo(DualModeEventFactory.EventDeliveryMode.DISTRIBUTED_KAFKA);

        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.SAAS_MULTI_TENANT))
                .isEqualTo(DualModeEventFactory.EventDeliveryMode.DISTRIBUTED_KAFKA);
    }
}
