package tech.kayys.numou.event.adapter.inmemory;

import io.smallrye.mutiny.Uni;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.spi.port.EventPublisherPort;
import tech.kayys.numou.event.spi.port.EventSubscriberPort;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Process-local event bus for standalone and modular-monolith compositions.
 *
 * <p>Handlers for a published event are invoked sequentially in subscription
 * order. A failed handler fails publication and prevents later handlers from
 * running. This is an in-process dispatch mechanism, not a durable queue:
 * process failure loses pending work and successful delivery is not persisted.
 */
public final class InMemoryEventBusAdapter implements EventPublisherPort, EventSubscriberPort {

    private static final Logger log = LoggerFactory.getLogger(InMemoryEventBusAdapter.class);

    private final Map<String, List<SubscriberRegistration>> subscribers = new ConcurrentHashMap<>();

    private record SubscriberRegistration(
            String id,
            Function<EventEnvelope<? extends BusinessEvent>, Uni<Void>> handler
    ) {}

    @Override
    public Uni<Void> publish(EventEnvelope<? extends BusinessEvent> envelope) {
        Objects.requireNonNull(envelope, "event envelope must not be null");

        List<SubscriberRegistration> matched = new ArrayList<>();
        List<SubscriberRegistration> exact = subscribers.get(envelope.eventType());
        if (exact != null) {
            matched.addAll(exact);
        }
        List<SubscriberRegistration> wildcard = subscribers.get("*");
        if (wildcard != null) {
            matched.addAll(wildcard);
        }

        if (matched.isEmpty()) {
            log.trace("No in-memory subscriber for event type: {}", envelope.eventType());
            return Uni.createFrom().voidItem();
        }

        Uni<Void> dispatch = Uni.createFrom().voidItem();
        for (SubscriberRegistration registration : matched) {
            dispatch = dispatch.chain(() -> invoke(registration, envelope));
        }
        return dispatch;
    }

    @Override
    public Uni<Void> publishAll(List<EventEnvelope<? extends BusinessEvent>> envelopes) {
        Objects.requireNonNull(envelopes, "event envelopes must not be null");
        Uni<Void> dispatch = Uni.createFrom().voidItem();
        for (EventEnvelope<? extends BusinessEvent> envelope : envelopes) {
            dispatch = dispatch.chain(() -> publish(envelope));
        }
        return dispatch;
    }

    @Override
    public SubscriptionHandle subscribe(
            String eventType,
            Function<EventEnvelope<? extends BusinessEvent>, Uni<Void>> handler) {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        Objects.requireNonNull(handler, "handler must not be null");

        String subscriptionId = UUID.randomUUID().toString();
        SubscriberRegistration registration = new SubscriberRegistration(subscriptionId, handler);
        subscribers.computeIfAbsent(eventType, ignored -> new CopyOnWriteArrayList<>()).add(registration);
        log.debug("Subscribed in-memory handler {} to {}", subscriptionId, eventType);
        return () -> subscriptionId;
    }

    @Override
    public void unsubscribe(SubscriptionHandle handle) {
        if (handle == null || handle.id() == null) {
            return;
        }
        String subscriptionId = handle.id();
        subscribers.values().forEach(registrations ->
                registrations.removeIf(registration -> registration.id().equals(subscriptionId)));
        subscribers.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    /** Removes all subscriptions. Intended for lifecycle shutdown and isolated tests. */
    public void clear() {
        subscribers.clear();
    }

    private Uni<Void> invoke(
            SubscriberRegistration registration,
            EventEnvelope<? extends BusinessEvent> envelope) {
        try {
            return Objects.requireNonNull(
                    registration.handler().apply(envelope),
                    "event handler returned a null Uni");
        } catch (RuntimeException failure) {
            return Uni.createFrom().failure(failure);
        }
    }
}
