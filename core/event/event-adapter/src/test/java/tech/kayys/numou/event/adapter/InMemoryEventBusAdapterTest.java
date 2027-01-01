package tech.kayys.numou.event.adapter;

import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.adapter.DualModeEventFactory.EventDeliveryMode;
import tech.kayys.numou.event.adapter.DualModeEventFactory.EventPorts;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

        bus.publish(envelope("ORD-101")).await().atMost(Duration.ofSeconds(5));

        assertThat(received.get()).isTrue();
        assertThat(orderIds).containsExactly("ORD-101");
    }

    @Test
    void shouldDeliverBatchAndHandlersSequentiallyInRegistrationOrder() {
        InMemoryEventBusAdapter bus = new InMemoryEventBusAdapter();
        List<String> calls = new ArrayList<>();
        bus.subscribe("order.created", event -> {
            calls.add("first:" + ((TestBusinessEvent) event.payload()).orderId());
            return Uni.createFrom().voidItem();
        });
        bus.subscribe("order.created", event -> {
            calls.add("second:" + ((TestBusinessEvent) event.payload()).orderId());
            return Uni.createFrom().voidItem();
        });

        bus.publishAll(List.of(envelope("one"), envelope("two")))
                .await().atMost(Duration.ofSeconds(5));

        assertThat(calls).containsExactly(
                "first:one", "second:one", "first:two", "second:two");
    }

    @Test
    void shouldFailPublicationWhenAHandlerFails() {
        InMemoryEventBusAdapter bus = new InMemoryEventBusAdapter();
        bus.subscribe("order.created", event ->
                Uni.createFrom().failure(new IllegalStateException("handler failed")));

        assertThatThrownBy(() -> bus.publish(envelope("failed")).await().atMost(Duration.ofSeconds(5)))
                .hasMessageContaining("handler failed");
    }

    @Test
    void shouldUseOneSharedBusForStandaloneAndModularMonolithPorts() {
        for (DeploymentTopology topology : List.of(
                DeploymentTopology.STANDALONE, DeploymentTopology.MODULAR_MONOLITH)) {
            EventDeliveryMode mode = DualModeEventFactory.resolveMode(topology);
            EventPorts ports = DualModeEventFactory.createPorts(mode, null, null);
            AtomicBoolean received = new AtomicBoolean();

            ports.subscriber().subscribe("order.created", event -> {
                received.set(true);
                return Uni.createFrom().voidItem();
            });
            ports.publisher().publish(envelope("shared"))
                    .await().atMost(Duration.ofSeconds(5));

            assertThat(received).as("topology %s uses one shared local bus", topology).isTrue();
        }
    }

    @Test
    void shouldRequireBothDistributedPortsAndNeverSilentlyFallback() {
        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.MICROSERVICE))
                .isEqualTo(EventDeliveryMode.DISTRIBUTED_KAFKA);
        assertThatThrownBy(() -> DualModeEventFactory.createPorts(
                EventDeliveryMode.DISTRIBUTED_KAFKA, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("distributed EventPublisherPort");
    }

    @Test
    void shouldUnsubscribeOnlyTheSelectedRegistration() {
        InMemoryEventBusAdapter bus = new InMemoryEventBusAdapter();
        List<String> calls = new ArrayList<>();
        var first = bus.subscribe("order.created", event -> {
            calls.add("first");
            return Uni.createFrom().voidItem();
        });
        bus.subscribe("order.created", event -> {
            calls.add("second");
            return Uni.createFrom().voidItem();
        });

        bus.unsubscribe(first);
        bus.publish(envelope("after-unsubscribe")).await().atMost(Duration.ofSeconds(5));

        assertThat(calls).containsExactly("second");
    }

    @Test
    void shouldResolveDeploymentMode() {
        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.STANDALONE))
                .isEqualTo(EventDeliveryMode.IN_MEMORY);
        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.MODULAR_MONOLITH))
                .isEqualTo(EventDeliveryMode.IN_MEMORY);
        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.MICROSERVICE))
                .isEqualTo(EventDeliveryMode.DISTRIBUTED_KAFKA);
        assertThat(DualModeEventFactory.resolveMode(DeploymentTopology.SAAS_MULTI_TENANT))
                .isEqualTo(EventDeliveryMode.DISTRIBUTED_KAFKA);
    }

    private static EventEnvelope<TestBusinessEvent> envelope(String orderId) {
        EventMetadata metadata = EventMetadata.of(
                UUID.randomUUID(), UUID.randomUUID(), "test-actor", CorrelationId.generate());
        return EventEnvelope.of(metadata,
                new TestBusinessEvent(UUID.randomUUID(), orderId, 50.0, Instant.now()));
    }
}
