package tech.kayys.numou.event.adapter.inmemory;

import io.smallrye.mutiny.Uni;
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
 * In-process event bus for standalone applications and modular monoliths.
 *
 * <p>The same instance must be composed as both publisher and subscriber.
 * Publication is deterministic: events in a batch and handlers for one event
 * are invoked sequentially in registration order. A handler failure fails the
 * publication; callers decide whether to retry, compensate, or report it.
 *
 * <p>This adapter is process-local and non-durable. It does not provide
 * persistence, cross-process delivery, replay, or crash recovery.
 */
public final class InMemoryEventBusAdapter implements EventPublisherPort, EventSubscriberPort {

    private static final String WILDCARD = "*";

    private final Map<String, List<SubscriberRegistration>> subscribers = new ConcurrentHashMap<>();

    private record SubscriberRegistration(
            String id,
            Function<EventEnvelope<? extends BusinessEvent>, Uni<Void>> handler
    ) {
    }

    @Override
    public Uni<Void> publish(EventEnvelope<? extends BusinessEvent> envelope) {
        Objects.requireNonNull(envelope, "Event envelope is required");

        return Uni.createFrom().voidItem().chain(() -> {
            List<SubscriberRegistration> matched = new ArrayList<>();
            List<SubscriberRegistration> exact = subscribers.get(envelope.eventType());
            if (exact != null) {
                matched.addAll(exact);
            }
            if (!WILDCARD.equals(envelope.eventType())) {
                List<SubscriberRegistration> wildcard = subscribers.get(WILDCARD);
                if (wildcard != null) {
                    matched.addAll(wildcard);
                }
            }

            Uni<Void> dispatch = Uni.createFrom().voidItem();
            for (SubscriberRegistration registration : matched) {
                dispatch = dispatch.chain(() -> Objects.requireNonNull(
                        registration.handler().apply(envelope),
                        "Event handler must return a Uni"));
            }
            return dispatch;
        });
    }

    @Override
    public Uni<Void> publishAll(List<EventEnvelope<? extends BusinessEvent>> envelopes) {
        Objects.requireNonNull(envelopes, "Event envelopes are required");
        Uni<Void> dispatch = Uni.createFrom().voidItem();
        for (EventEnvelope<? extends BusinessEvent> envelope : List.copyOf(envelopes)) {
            Objects.requireNonNull(envelope, "Event envelope is required");
            dispatch = dispatch.chain(() -> publish(envelope));
        }
        return dispatch;
    }

    @Override
    public SubscriptionHandle subscribe(
            String eventType,
            Function<EventEnvelope<? extends BusinessEvent>, Uni<Void>> handler) {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("Event type is required");
        }
        Objects.requireNonNull(handler, "Event handler is required");

        String subscriptionId = UUID.randomUUID().toString();
        subscribers.computeIfAbsent(eventType, ignored -> new CopyOnWriteArrayList<>())
                .add(new SubscriberRegistration(subscriptionId, handler));
        return () -> subscriptionId;
    }

    @Override
    public void unsubscribe(SubscriptionHandle handle) {
        if (handle == null) {
            return;
        }
        String subscriptionId = handle.id();
        subscribers.values().forEach(registrations ->
                registrations.removeIf(registration -> registration.id().equals(subscriptionId)));
        subscribers.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    /** Removes every in-process subscription. Intended for lifecycle shutdown and tests. */
    public void clear() {
        subscribers.clear();
    }
}
