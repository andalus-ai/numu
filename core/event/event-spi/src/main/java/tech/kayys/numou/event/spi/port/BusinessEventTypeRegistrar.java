package tech.kayys.numou.event.spi.port;

import tech.kayys.numou.event.domain.BusinessEvent;

/**
 * Narrow registration capability exposed to bounded-context event registrations.
 * Implementations must use stable public event type names and concrete payload classes.
 */
@FunctionalInterface
public interface BusinessEventTypeRegistrar {
    void register(String eventType, Class<? extends BusinessEvent> payloadType);
}
