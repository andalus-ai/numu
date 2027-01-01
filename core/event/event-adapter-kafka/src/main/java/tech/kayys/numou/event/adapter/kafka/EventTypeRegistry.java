package tech.kayys.numou.event.adapter.kafka;

/**
 * @deprecated Implement the transport-neutral
 * {@link tech.kayys.numou.event.spi.port.EventTypeRegistry} contract instead.
 * This alias remains for source compatibility with existing Kafka integrations.
 */
@Deprecated
public interface EventTypeRegistry extends tech.kayys.numou.event.spi.port.EventTypeRegistry {
}
