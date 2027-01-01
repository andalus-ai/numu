package tech.kayys.numou.event.application.registry;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

        assertThat(registry.find("order.created", EventVersion.of(1, 0))).contains(OrderCreated.class);
        assertThat(registry.find("order.created", EventVersion.of(2, 0))).contains(OrderCreatedV2.class);
        assertThat(registry.find("order.created", EventVersion.of(1, 1))).isEmpty();
        assertThat(registry.find("order.cancelled", EventVersion.of(1, 0))).isEmpty();
    }

    @Test
    void identicalRegistrationIsIdempotentButConflictsAreRejected() {
        VersionedEventTypeRegistry registry = new VersionedEventTypeRegistry();
        registry.register("order.created", EventVersion.of(1, 0), OrderCreated.class);
        registry.register("order.created", EventVersion.of(1, 0), OrderCreated.class);

        assertThatThrownBy(() ->
                registry.register("order.created", EventVersion.of(1, 0), OrderCreatedV2.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Conflicting payload type");
    }

    @Test
    void rejectsInvalidRegistrations() {
        VersionedEventTypeRegistry registry = new VersionedEventTypeRegistry();
        assertThatThrownBy(() -> registry.register(" ", EventVersion.V1, OrderCreated.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> registry.register("order.created", null, OrderCreated.class))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> registry.register("order.created", EventVersion.V1, BusinessEvent.class))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
