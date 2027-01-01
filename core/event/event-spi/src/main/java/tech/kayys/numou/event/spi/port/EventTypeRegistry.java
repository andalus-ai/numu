package tech.kayys.numou.event.spi.port;

import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;

import java.util.Optional;

/**
 * Application-owned allow-list for public business-event payload contracts.
 *
 * <p>Lookup is exact on the stable event type and contract version. Wire data
 * must never be used to resolve an arbitrary Java class. Implementations should
 * register only concrete, reviewed payload classes and reject conflicting
 * registrations for the same contract key.
 */
public interface EventTypeRegistry {

    Optional<Class<? extends BusinessEvent>> find(String eventType, EventVersion version);
}
