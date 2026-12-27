package tech.kayys.numou.reliability.adapter;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import tech.kayys.numou.event.spi.port.BusinessEventTypeRegistration;
import tech.kayys.numou.reliability.adapter.json.JsonDomainEvent;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReliabilityProducerTest {

    record BookingHeld(UUID eventId, Instant occurredAt) implements BusinessEvent {
        @Override public String eventType() { return "events.booking.held"; }
        @Override public EventVersion eventVersion() { return EventVersion.V1; }
    }

    @Test
    void includesBoundedContextRegistrationsAndKeepsGenericFallback() {
        BusinessEventTypeRegistration events = registrar -> registrar.register("events.booking.held", BookingHeld.class);

        var registry = ReliabilityProducer.buildRegistry(java.util.List.of(events));

        assertThat(registry.classFor("events.booking.held")).isEqualTo(BookingHeld.class);
        assertThat(registry.classFor("unregistered.context.event")).isEqualTo(JsonDomainEvent.class);
    }

    @Test
    void rejectsConflictingBoundedContextRegistrationsAtStartup() {
        BusinessEventTypeRegistration first = registrar -> registrar.register("shared.event", BookingHeld.class);
        BusinessEventTypeRegistration second = registrar -> registrar.register("shared.event", JsonDomainEvent.class);

        assertThatThrownBy(() -> ReliabilityProducer.buildRegistry(java.util.List.of(first, second)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already registered");
    }
}
