package tech.kayys.numou.reliability.application.inbox;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.reliability.spi.port.InboxStorePort;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/** Deduplicates inbound events per logical consumer and serializes delivery with a durable lease. */
public final class InboxProcessor {
    private static final Duration DEFAULT_CLAIM_LEASE = Duration.ofMinutes(5);
    private final InboxStorePort inbox;
    private final Duration claimLease;

    public InboxProcessor(InboxStorePort inbox) {
        this(inbox, DEFAULT_CLAIM_LEASE);
    }

    public InboxProcessor(InboxStorePort inbox, Duration claimLease) {
        this.inbox = Objects.requireNonNull(inbox, "inbox cannot be null");
        this.claimLease = Objects.requireNonNull(claimLease, "claimLease cannot be null");
        if (claimLease.isZero() || claimLease.isNegative()) {
            throw new IllegalArgumentException("claimLease must be positive");
        }
    }

    /** Compatibility entry point for the default logical consumer. */
    public Uni<Boolean> process(String eventId, String eventType, Supplier<Uni<Void>> handler) {
        return process(InboxStorePort.DEFAULT_CONSUMER, eventId, eventType, handler);
    }

    /**
     * @return true when this consumer acquired the claim and handled the event;
     * false when already handled or another worker owns a live claim.
     */
    public Uni<Boolean> process(String consumerName, String eventId, String eventType, Supplier<Uni<Void>> handler) {
        if (consumerName == null || consumerName.isBlank()) throw new IllegalArgumentException("consumerName cannot be blank");
        Objects.requireNonNull(eventId, "eventId cannot be null");
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(handler, "handler cannot be null");
        return inbox.recordArrival(consumerName, eventId, eventType).flatMap(arrival -> {
            if (arrival.entry().alreadyProcessed()) return Uni.createFrom().item(false);
            final UUID token = UUID.randomUUID();
            final Instant now = Instant.now();
            return inbox.claim(consumerName, eventId, token, now, now.plus(claimLease)).flatMap(acquired -> {
                if (!acquired) return Uni.createFrom().item(false);
                return Uni.createFrom().<Void>deferred(handler::get)
                        .onFailure().recoverWithUni(failure ->
                                inbox.releaseClaim(consumerName, eventId, token)
                                        .onFailure().recoverWithItem((Void) null)
                                        .flatMap(ignored -> Uni.<Void>createFrom().failure(failure)))
                        .flatMap(ignored -> inbox.markHandled(consumerName, eventId, token))
                        .flatMap(completed -> completed
                                ? Uni.createFrom().item(true)
                                : Uni.createFrom().failure(new IllegalStateException("Inbox claim expired or was superseded before completion")));
            });
        });
    }
}
