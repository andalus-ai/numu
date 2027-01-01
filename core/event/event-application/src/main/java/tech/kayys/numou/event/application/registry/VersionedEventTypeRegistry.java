package tech.kayys.numou.event.application.registry;

import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import tech.kayys.numou.event.spi.port.EventTypeRegistry;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe, explicit event-contract allow-list for an application process.
 *
 * <p>Registration is exact by (event type, contract version). Re-registering
 * the same class is idempotent; assigning a different class to an existing
 * key is rejected. This class performs no classpath scanning or reflection
 * based on untrusted wire data.
 */
public final class VersionedEventTypeRegistry implements EventTypeRegistry {

    private record ContractKey(String eventType, EventVersion version) {}

    private final ConcurrentMap<ContractKey, Class<? extends BusinessEvent>> contracts =
            new ConcurrentHashMap<>();

    public void register(
            String eventType,
            EventVersion version,
            Class<? extends BusinessEvent> payloadType) {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        Objects.requireNonNull(version, "event version must not be null");
        Objects.requireNonNull(payloadType, "payload type must not be null");
        if (payloadType.isInterface() || java.lang.reflect.Modifier.isAbstract(payloadType.getModifiers())) {
            throw new IllegalArgumentException("event payload type must be concrete");
        }

        ContractKey key = new ContractKey(eventType, version);
        Class<? extends BusinessEvent> existing = contracts.putIfAbsent(key, payloadType);
        if (existing != null && !existing.equals(payloadType)) {
            throw new IllegalStateException(
                    "Conflicting payload type for event contract " + eventType + "@" + version);
        }
    }

    @Override
    public Optional<Class<? extends BusinessEvent>> find(String eventType, EventVersion version) {
        if (eventType == null || eventType.isBlank() || version == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(contracts.get(new ContractKey(eventType, version)));
    }
}
