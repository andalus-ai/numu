package tech.kayys.numou.reliability.adapter.postgres;

import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.sqlclient.Pool;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.reliability.inbox.InboxArrival;
import tech.kayys.numou.reliability.inbox.InboxEntry;
import tech.kayys.numou.reliability.spi.port.InboxStorePort;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

/** PostgreSQL inbox with consumer-scoped receipts and atomic token-fenced leases. */
@ApplicationScoped
public class PgInboxStore implements InboxStorePort {
    static final String INSERT = """
            INSERT INTO platform_inbox (entry_id, consumer_name, event_id, event_type, received_at)
            VALUES ($1, $2, $3, $4, $5)
            ON CONFLICT (consumer_name, event_id) DO NOTHING RETURNING entry_id""";
    static final String BY_EVENT = """
            SELECT entry_id, event_id, event_type, received_at, handled
              FROM platform_inbox WHERE consumer_name = $1 AND event_id = $2""";
    static final String BY_ID = "SELECT entry_id, event_id, event_type, received_at, handled FROM platform_inbox WHERE entry_id = $1";
    static final String CLAIM = """
            UPDATE platform_inbox
               SET processing_token = $3, locked_until = clock_timestamp() + ($5 - $4)
             WHERE consumer_name = $1 AND event_id = $2 AND handled = false
               AND (locked_until IS NULL OR locked_until <= clock_timestamp())
            RETURNING entry_id""";
    static final String RELEASE = """
            UPDATE platform_inbox SET processing_token = NULL, locked_until = NULL
             WHERE consumer_name = $1 AND event_id = $2 AND processing_token = $3 AND handled = false""";
    static final String MARK = """
            UPDATE platform_inbox
               SET handled = true, processing_token = NULL, locked_until = NULL
             WHERE consumer_name = $1 AND event_id = $2 AND processing_token = $3 AND handled = false AND locked_until > clock_timestamp()""";

    @Inject Pool pool;

    @Override
    public Uni<InboxArrival> recordArrival(String eventId, String eventType) {
        return recordArrival(DEFAULT_CONSUMER, eventId, eventType);
    }

    @Override
    public Uni<InboxArrival> recordArrival(String consumerName, String eventId, String eventType) {
        requireConsumer(consumerName);
        final InboxEntry fresh = InboxEntry.firstArrival(eventId, eventType);
        return pool.preparedQuery(INSERT)
                .execute(Tuple.of(fresh.entryId(), consumerName, eventId, eventType, fresh.receivedAt().atOffset(ZoneOffset.UTC)))
                .flatMap(rows -> rows.iterator().hasNext()
                        ? Uni.createFrom().item(new InboxArrival(fresh, true))
                        : pool.preparedQuery(BY_EVENT).execute(Tuple.of(consumerName, eventId))
                                .map(r -> new InboxArrival(toEntry(r.iterator().next()), false)));
    }

    @Override
    public Uni<Boolean> alreadyHandled(String eventId) {
        return alreadyHandled(DEFAULT_CONSUMER, eventId);
    }

    @Override
    public Uni<Boolean> alreadyHandled(String consumerName, String eventId) {
        requireConsumer(consumerName);
        return pool.preparedQuery(BY_EVENT).execute(Tuple.of(consumerName, eventId))
                .map(r -> r.iterator().hasNext() && r.iterator().next().getBoolean("handled"));
    }

    @Override
    public Uni<Boolean> claim(String eventId, UUID token, Instant now, Instant leaseUntil) {
        return claim(DEFAULT_CONSUMER, eventId, token, now, leaseUntil);
    }

    @Override
    public Uni<Boolean> claim(String consumerName, String eventId, UUID token, Instant now, Instant leaseUntil) {
        requireConsumer(consumerName);
        return pool.preparedQuery(CLAIM)
                .execute(Tuple.of(consumerName, eventId, token, now.atOffset(ZoneOffset.UTC), leaseUntil.atOffset(ZoneOffset.UTC)))
                .map(rows -> rows.iterator().hasNext());
    }

    @Override
    public Uni<Void> releaseClaim(String eventId, UUID token) {
        return releaseClaim(DEFAULT_CONSUMER, eventId, token);
    }

    @Override
    public Uni<Void> releaseClaim(String consumerName, String eventId, UUID token) {
        requireConsumer(consumerName);
        return pool.preparedQuery(RELEASE).execute(Tuple.of(consumerName, eventId, token)).replaceWithVoid();
    }

    @Override
    public Uni<Boolean> markHandled(String eventId, UUID token) {
        return markHandled(DEFAULT_CONSUMER, eventId, token);
    }

    @Override
    public Uni<Boolean> markHandled(String consumerName, String eventId, UUID token) {
        requireConsumer(consumerName);
        return pool.preparedQuery(MARK).execute(Tuple.of(consumerName, eventId, token)).map(rows -> rows.rowCount() > 0);
    }

    @Override
    public Uni<InboxEntry> findById(UUID entryId) {
        return pool.preparedQuery(BY_ID).execute(Tuple.of(entryId))
                .map(r -> r.iterator().hasNext() ? toEntry(r.iterator().next()) : null);
    }

    private void requireConsumer(String consumerName) {
        if (consumerName == null || consumerName.isBlank()) throw new IllegalArgumentException("consumerName cannot be blank");
    }

    private InboxEntry toEntry(Row r) {
        return new InboxEntry(r.getUUID("entry_id"), r.getString("event_id"), r.getString("event_type"),
                r.getOffsetDateTime("received_at").toInstant(), r.getBoolean("handled"));
    }
}
