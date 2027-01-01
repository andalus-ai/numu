package tech.kayys.numou.reliability.spi.port;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.reliability.inbox.InboxArrival;
import tech.kayys.numou.reliability.inbox.InboxEntry;
import java.time.Instant;
import java.util.UUID;

/** Durable inbox contract with consumer-scoped deduplication and token-fenced completion. */
public interface InboxStorePort {
    String DEFAULT_CONSUMER = "default";

    Uni<InboxArrival> recordArrival(String eventId, String eventType);
    Uni<Boolean> alreadyHandled(String eventId);
    Uni<Boolean> claim(String eventId, UUID claimToken, Instant now, Instant leaseUntil);
    Uni<Void> releaseClaim(String eventId, UUID claimToken);
    Uni<Boolean> markHandled(String eventId, UUID claimToken);
    Uni<InboxEntry> findById(UUID entryId);

    /**
     * Consumer-aware variants. Adapters should override these methods to persist
     * a distinct receipt per logical consumer. The defaults preserve source
     * compatibility for existing single-consumer adapters.
     */
    default Uni<InboxArrival> recordArrival(String consumerName, String eventId, String eventType) {
        requireConsumer(consumerName);
        if (!DEFAULT_CONSUMER.equals(consumerName)) {
            return Uni.createFrom().failure(new UnsupportedOperationException("adapter does not support consumer-scoped inbox receipts"));
        }
        return recordArrival(eventId, eventType);
    }

    default Uni<Boolean> alreadyHandled(String consumerName, String eventId) {
        requireConsumer(consumerName);
        if (!DEFAULT_CONSUMER.equals(consumerName)) {
            return Uni.createFrom().failure(new UnsupportedOperationException("adapter does not support consumer-scoped inbox receipts"));
        }
        return alreadyHandled(eventId);
    }

    default Uni<Boolean> claim(String consumerName, String eventId, UUID claimToken, Instant now, Instant leaseUntil) {
        requireConsumer(consumerName);
        if (!DEFAULT_CONSUMER.equals(consumerName)) {
            return Uni.createFrom().failure(new UnsupportedOperationException("adapter does not support consumer-scoped inbox receipts"));
        }
        return claim(eventId, claimToken, now, leaseUntil);
    }

    default Uni<Void> releaseClaim(String consumerName, String eventId, UUID claimToken) {
        requireConsumer(consumerName);
        if (!DEFAULT_CONSUMER.equals(consumerName)) {
            return Uni.createFrom().failure(new UnsupportedOperationException("adapter does not support consumer-scoped inbox receipts"));
        }
        return releaseClaim(eventId, claimToken);
    }

    default Uni<Boolean> markHandled(String consumerName, String eventId, UUID claimToken) {
        requireConsumer(consumerName);
        if (!DEFAULT_CONSUMER.equals(consumerName)) {
            return Uni.createFrom().failure(new UnsupportedOperationException("adapter does not support consumer-scoped inbox receipts"));
        }
        return markHandled(eventId, claimToken);
    }

    private static void requireConsumer(String consumerName) {
        if (consumerName == null || consumerName.isBlank()) {
            throw new IllegalArgumentException("consumerName cannot be blank");
        }
    }
}
