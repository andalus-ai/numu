package tech.kayys.numou.event.adapter;

import tech.kayys.numou.event.adapter.inmemory.InMemoryEventBusAdapter;
import tech.kayys.numou.event.spi.port.EventPublisherPort;
import tech.kayys.numou.event.spi.port.EventSubscriberPort;
import tech.kayys.numou.foundation.kernel.deployment.DeploymentTopology;

import java.util.Objects;

/**
 * Selects event ports from deployment topology.
 *
 * <p>Standalone and modular-monolith deployments use one shared in-memory
 * bus instance for both ports. Distributed deployments require explicitly
 * configured publisher and subscriber adapters; there is no silent fallback.
 */
public final class DualModeEventFactory {

    private DualModeEventFactory() {
    }

    public enum EventDeliveryMode {
        IN_MEMORY,
        DISTRIBUTED_KAFKA
    }

    /** A publisher/subscriber pair that shares the same in-memory bus when local. */
    public record EventPorts(EventPublisherPort publisher, EventSubscriberPort subscriber) {
        public EventPorts {
            Objects.requireNonNull(publisher, "Event publisher is required");
            Objects.requireNonNull(subscriber, "Event subscriber is required");
        }
    }

    public static EventDeliveryMode resolveMode(DeploymentTopology topology) {
        if (topology == null || topology.isStandalone() || topology == DeploymentTopology.MODULAR_MONOLITH) {
            return EventDeliveryMode.IN_MEMORY;
        }
        return EventDeliveryMode.DISTRIBUTED_KAFKA;
    }

    /** Creates one bus instance implementing both ports. */
    public static InMemoryEventBusAdapter createInMemoryBus() {
        return new InMemoryEventBusAdapter();
    }

    /** Creates a correctly paired local publisher and subscriber over one bus instance. */
    public static EventPorts createInMemoryPorts() {
        InMemoryEventBusAdapter bus = createInMemoryBus();
        return new EventPorts(bus, bus);
    }

    /**
     * Composes ports for the selected mode. In-memory mode ignores distributed
     * adapters; distributed mode requires both configured adapters.
     */
    public static EventPorts createPorts(
            EventDeliveryMode mode,
            EventPublisherPort distributedPublisher,
            EventSubscriberPort distributedSubscriber) {
        Objects.requireNonNull(mode, "Event delivery mode is required");
        if (mode == EventDeliveryMode.IN_MEMORY) {
            return createInMemoryPorts();
        }
        return new EventPorts(
                Objects.requireNonNull(distributedPublisher,
                        "A configured distributed EventPublisherPort is required"),
                Objects.requireNonNull(distributedSubscriber,
                        "A configured distributed EventSubscriberPort is required"));
    }

    /**
     * @deprecated Compose both local ports together with {@link #createInMemoryPorts()}.
     * This single-port method cannot guarantee publisher/subscriber share one bus.
     */
    @Deprecated(forRemoval = true)
    public static EventPublisherPort createPublisher(
            EventDeliveryMode mode, EventPublisherPort distributedPublisher) {
        Objects.requireNonNull(mode, "Event delivery mode is required");
        if (mode == EventDeliveryMode.IN_MEMORY) {
            throw localPairRequired();
        }
        return Objects.requireNonNull(
                distributedPublisher, "A configured distributed EventPublisherPort is required");
    }

    /**
     * @deprecated Compose both local ports together with {@link #createInMemoryPorts()}.
     * This single-port method cannot guarantee publisher/subscriber share one bus.
     */
    @Deprecated(forRemoval = true)
    public static EventSubscriberPort createSubscriber(
            EventDeliveryMode mode, EventSubscriberPort distributedSubscriber) {
        Objects.requireNonNull(mode, "Event delivery mode is required");
        if (mode == EventDeliveryMode.IN_MEMORY) {
            throw localPairRequired();
        }
        return Objects.requireNonNull(
                distributedSubscriber, "A configured distributed EventSubscriberPort is required");
    }

    /**
     * @deprecated Use {@link #createPorts(EventDeliveryMode, EventPublisherPort, EventSubscriberPort)}.
     */
    @Deprecated(forRemoval = true)
    public static EventPublisherPort createPublisher(EventDeliveryMode mode) {
        Objects.requireNonNull(mode, "Event delivery mode is required");
        throw new IllegalStateException(
                "Single-port event composition is unsupported; use createPorts(...) or createInMemoryPorts()");
    }

    /**
     * @deprecated Use {@link #createPorts(EventDeliveryMode, EventPublisherPort, EventSubscriberPort)}.
     */
    @Deprecated(forRemoval = true)
    public static EventSubscriberPort createSubscriber(EventDeliveryMode mode) {
        Objects.requireNonNull(mode, "Event delivery mode is required");
        if (mode == EventDeliveryMode.DISTRIBUTED_KAFKA) {
            throw distributedTransportRequired();
        }
        return createInMemoryBus();
    }

    private static IllegalStateException localPairRequired() {
        return new IllegalStateException(
                "In-memory publisher and subscriber must share one bus; use createInMemoryPorts()");
    }

    private static IllegalStateException distributedTransportRequired() {
        return new IllegalStateException(
                "Distributed event transport requires explicitly configured "
                        + "EventPublisherPort and EventSubscriberPort adapters");
    }
}
