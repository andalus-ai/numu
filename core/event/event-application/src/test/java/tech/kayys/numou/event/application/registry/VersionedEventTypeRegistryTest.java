package tech.kayys.numou.event.application.registry;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionedEventTypeRegistryTest {

    record OrderCreated(UUID eventId, Instant occurredAt) implements BusinessEvent {
        @Override public String eventType() { return "order.created"; }
        @Override public EventVersion eventVersion() { return EventVersion.of(1, 0); }
    }

    record OrderCreatedV2(UUID eventId, Instant occurredAt) implements BusinessEvent {
        @Override public String eventType() { return "order.created"; }
        @Override public EventVersion eventVersion() { return EventVersion.of(2, 0); }
    }

    @Test
    void resolvesOnlyExactEventTypeAndVersion() {
        VersionedEventTypeRegistry registry = new VersionedEventTypeRegistry();
        registry.register("order.created", EventVersion.of(1, 0), OrderCreated.class);
        registry.register("order.created", EventVersion.of(2, 0), OrderCreatedV2.class);

        assertEquals(OrderCreated.class, registry.find("order.created", EventVersion.of(1, 0)).orElseThrow());
        assertEquals(OrderCreatedV2.class, registry.find("order.created", EventVersion.of(2, 0)).orElseThrow());
        assertTrue(registry.find("order.created", EventVersion.of(1, 1)).isEmpty());
        assertTrue(registry.find("order.cancelled", EventVersion.of(1, 0)).isEmpty());
    }

    @Test
    void identicalRegistrationIsIdempotentButConflictsAreRejected() {
        VersionedEventTypeRegistry registry = new VersionedEventTypeRegistry();
        registry.register("order.created", EventVersion.of(1, 0), OrderCreated.class);
        registry.register("order.created", EventVersion.of(1, 0), OrderCreated.class);

        IllegalStateException failure = assertThrows(IllegalStateException.class, () ->
                registry.register("order.created", EventVersion.of(1, 0), OrderCreatedV2.class));
        assertTrue(failure.getMessage().contains("Conflicting payload type"));
    }

    @Test
    void rejectsInvalidRegistrations() {
        VersionedEventTypeRegistry registry = new VersionedEventTypeRegistry();
        assertThrows(IllegalArgumentException.class,
                () -> registry.register(" ", EventVersion.V1, OrderCreated.class));
        assertThrows(NullPointerException.class,
                () -> registry.register("order.created", null, OrderCreated.class));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register("order.created", EventVersion.V1, BusinessEvent.class));
    }
}
