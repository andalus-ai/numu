package tech.kayys.numou.reliability.application;

import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.identifier.CorrelationId;
import tech.kayys.numou.event.domain.valueobject.EventMetadata;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import tech.kayys.numou.event.spi.port.EventPublisherPort;
import tech.kayys.numou.reliability.application.idempotency.DuplicateRequestException;
import tech.kayys.numou.reliability.application.idempotency.IdempotentExecutor;
import tech.kayys.numou.reliability.application.inbox.InboxProcessor;
import tech.kayys.numou.reliability.application.outbox.OutboxRelayService;
import tech.kayys.numou.reliability.idempotency.IdempotencyOutcome;
import tech.kayys.numou.reliability.inbox.InboxArrival;
import tech.kayys.numou.reliability.inbox.InboxEntry;
import tech.kayys.numou.reliability.outbox.OutboxClaim;
import tech.kayys.numou.reliability.outbox.OutboxEntry;
import tech.kayys.numou.reliability.retry.RetryPolicy;
import tech.kayys.numou.reliability.spi.port.IdempotencyStorePort;
import tech.kayys.numou.reliability.spi.port.InboxStorePort;
import tech.kayys.numou.reliability.spi.port.OutboxStorePort;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReliabilityApplicationTest {

    record Sample(UUID eventId, Instant occurredAt) implements BusinessEvent {
        public String eventType() { return "test.sample.happened"; }
        public EventVersion eventVersion() { return EventVersion.V1; }
    }

    private static OutboxEntry entry() {
        return entry(UUID.randomUUID());
    }

    private static OutboxEntry entry(UUID tenantId) {
        final var meta = EventMetadata.of(tenantId, null, "tester", CorrelationId.generate());
        return OutboxEntry.pending(EventEnvelope.of(meta, new Sample(UUID.randomUUID(), Instant.now())));
    }

    static final class MemOutbox implements OutboxStorePort {
        final Map<UUID, OutboxEntry> rows = new LinkedHashMap<>();
        final Map<UUID, OutboxClaim> claims = new HashMap<>();
        Instant now = Instant.now().plusSeconds(1);
        public Uni<Void> append(List<OutboxEntry> es) { es.forEach(e -> rows.put(e.entryId(), e)); return Uni.createFrom().voidItem(); }
        public Uni<List<OutboxClaim>> nextDue(UUID tenantId, int limit) {
            final var due = rows.values().stream()
                    .filter(e -> tenantId.equals(e.envelope().metadata().tenantId()))
                    .filter(e -> e.isDue(now) && !e.exhausted())
                    .filter(e -> !claims.containsKey(e.entryId()) || !claims.get(e.entryId()).leaseUntil().isAfter(now))
                    .limit(limit).map(e -> {
                        final var claim = new OutboxClaim(e, UUID.randomUUID(), now.plusSeconds(30));
                        claims.put(e.entryId(), claim);
                        return claim;
                    }).toList();
            return Uni.createFrom().item(due);
        }
        public Uni<List<OutboxClaim>> nextDue(int limit) {
            final var due = rows.values().stream()
                    .filter(e -> e.isDue(now) && !e.exhausted())
                    .filter(e -> !claims.containsKey(e.entryId()) || !claims.get(e.entryId()).leaseUntil().isAfter(now))
                    .limit(limit).map(e -> {
                        final var claim = new OutboxClaim(e, UUID.randomUUID(), now.plusSeconds(30));
                        claims.put(e.entryId(), claim);
                        return claim;
                    }).toList();
            return Uni.createFrom().item(due);
        }
        public Uni<Boolean> update(OutboxClaim claim, OutboxEntry e) {
            final var current = claims.get(claim.entry().entryId());
            if (current == null || !current.token().equals(claim.token()) || !current.leaseUntil().isAfter(now)) return Uni.createFrom().item(false);
            rows.put(e.entryId(), e);
            claims.remove(e.entryId());
            return Uni.createFrom().item(true);
        }
        public Uni<OutboxEntry> findById(UUID id) { return Uni.createFrom().item(rows.get(id)); }
        public Uni<Long> countPending() { return Uni.createFrom().item(rows.values().stream().filter(e -> !e.published()).count()); }
    }

    static class ScriptedPublisher implements EventPublisherPort {
        final Deque<Throwable> failures = new ArrayDeque<>();
        final List<EventEnvelope<? extends BusinessEvent>> sent = new ArrayList<>();
        public Uni<Void> publish(EventEnvelope<? extends BusinessEvent> e) {
            final var f = failures.poll();
            if (f != null) return Uni.createFrom().failure(f);
            sent.add(e); return Uni.createFrom().voidItem();
        }
        public Uni<Void> publishAll(List<EventEnvelope<? extends BusinessEvent>> es) { es.forEach(x -> publish(x)); return Uni.createFrom().voidItem(); }
    }

    private OutboxRelayService relay(MemOutbox store, ScriptedPublisher pub) {
        return new OutboxRelayService(store, pub, RetryPolicy.DEFAULT, 50, () -> store.now, () -> 0.5,
                OutboxRelayService.defaultClassifier());
    }

    // ---- outbox ----

    @Test
    void expiredOutboxClaimCannotOverwriteNewOwnersResult() {
        final var store = new MemOutbox();
        final var event = entry();
        store.append(List.of(event)).await().indefinitely();
        final var firstClaim = store.nextDue(1).await().indefinitely().get(0);
        store.now = firstClaim.leaseUntil().plusMillis(1);
        final var secondClaim = store.nextDue(1).await().indefinitely().get(0);
        assertThat(store.update(firstClaim, firstClaim.entry().markPublished()).await().indefinitely()).isFalse();
        assertThat(store.update(secondClaim, secondClaim.entry().markPublished()).await().indefinitely()).isTrue();
        assertThat(store.rows.get(event.entryId()).published()).isTrue();
    }

    @Test
    void tenantScopedClaimsNeverReturnAnotherTenantsEntries() {
        final var store = new MemOutbox();
        final UUID tenantA = UUID.randomUUID();
        final UUID tenantB = UUID.randomUUID();
        final var metadata = EventMetadata.of(tenantA, null, "tester", CorrelationId.generate());
        final var event = new OutboxEntry(UUID.randomUUID(),
                EventEnvelope.of(metadata, new Sample(UUID.randomUUID(), Instant.now())),
                store.now, store.now, 0, false, null);
        store.append(List.of(event)).await().indefinitely();

        assertThat(store.nextDue(tenantB, 1).await().indefinitely()).isEmpty();
        assertThat(store.nextDue(tenantA, 1).await().indefinitely()).hasSize(1);
    }

    @Test
    void relaysDueEntriesAndMarksThemPublished() {
        final var store = new MemOutbox(); final var pub = new ScriptedPublisher();
        final var a = entry(); final var b = entry();
        store.append(List.of(a, b)).await().indefinitely();
        assertThat(relay(store, pub).runOnce().await().indefinitely()).isEqualTo(2);
        assertThat(pub.sent).hasSize(2);
        assertThat(store.rows.values()).allMatch(OutboxEntry::published);
        assertThat(relay(store, pub).runOnce().await().indefinitely()).isZero(); // nothing left
    }

    @Test
    void transientFailureBacksOffThenSucceeds() {
        final var store = new MemOutbox(); final var pub = new ScriptedPublisher();
        final var e = entry(); store.append(List.of(e)).await().indefinitely();
        pub.failures.add(new IllegalStateException("broker down"));

        assertThat(relay(store, pub).runOnce().await().indefinitely()).isZero();
        final var afterFail = store.rows.get(e.entryId());
        assertThat(afterFail.attempts()).isEqualTo(1);
        assertThat(afterFail.availableAt()).isAfter(store.now);       // backed off
        assertThat(relay(store, pub).runOnce().await().indefinitely()).isZero(); // not due yet

        store.now = afterFail.availableAt().plusSeconds(1);
        assertThat(relay(store, pub).runOnce().await().indefinitely()).isEqualTo(1);
        assertThat(store.rows.get(e.entryId()).published()).isTrue();
    }

    @Test
    void tenantScopedRelayPublishesOnlyTheSelectedTenantsEvents() {
        final var store = new MemOutbox();
        final var pub = new ScriptedPublisher();
        final UUID tenantA = UUID.randomUUID();
        final UUID tenantB = UUID.randomUUID();
        final var eventA = entry(tenantA);
        final var eventB = entry(tenantB);
        store.append(List.of(eventA, eventB)).await().indefinitely();

        assertThat(relay(store, pub).runOnce(tenantA).await().indefinitely()).isEqualTo(1);
        assertThat(pub.sent).hasSize(1);
        assertThat(pub.sent.get(0).metadata().tenantId()).isEqualTo(tenantA);
        assertThat(store.rows.get(eventA.entryId()).published()).isTrue();
        assertThat(store.rows.get(eventB.entryId()).published()).isFalse();
    }

    @Test
    void oneFailingEntryDoesNotBlockTheRestOfTheBatch() {
        final var store = new MemOutbox(); final var pub = new ScriptedPublisher();
        final var bad = entry(); final var good = entry();
        store.append(List.of(bad, good)).await().indefinitely();
        pub.failures.add(new IllegalStateException("first send fails"));
        assertThat(relay(store, pub).runOnce().await().indefinitely()).isEqualTo(1);
        assertThat(store.rows.get(good.entryId()).published()).isTrue();
        assertThat(store.rows.get(bad.entryId()).published()).isFalse();
    }

    @Test
    void permanentFailureIsDeadLetteredImmediately() {
        final var store = new MemOutbox(); final var pub = new ScriptedPublisher();
        final var e = entry(); store.append(List.of(e)).await().indefinitely();
        pub.failures.add(new IllegalArgumentException("cannot serialise"));
        relay(store, pub).runOnce().await().indefinitely();
        final var row = store.rows.get(e.entryId());
        assertThat(row.exhausted()).isTrue();
        assertThat(row.published()).isFalse();
        store.now = store.now.plus(Duration.ofDays(1));
        assertThat(relay(store, pub).runOnce().await().indefinitely()).isZero(); // never retried
    }

    @Test
    void entryIsMarkedPublishedOnlyAfterTransportAck() {
        final var store = new MemOutbox();
        final var neverAcks = new ScriptedPublisher() {
            @Override public Uni<Void> publish(EventEnvelope<? extends BusinessEvent> e) {
                assertThat(store.rows.values()).noneMatch(OutboxEntry::published); // still unpublished while sending
                return super.publish(e);
            }
        };
        store.append(List.of(entry())).await().indefinitely();
        relay(store, neverAcks).runOnce().await().indefinitely();
    }

    // ---- idempotency ----

    static final class MemIdempotency implements IdempotencyStorePort {
        final Map<String, String> results = new ConcurrentHashMap<>();
        public Uni<IdempotencyOutcome> claim(String key, String scope) {
            final var k = scope + "|" + key;
            final var prev = results.putIfAbsent(k, "");
            return Uni.createFrom().item(prev == null
                    ? IdempotencyOutcome.proceed(Instant.now())
                    : IdempotencyOutcome.duplicate(Instant.now(), prev));
        }
        public Uni<Void> recordResult(String key, String scope, String ref) { results.put(scope + "|" + key, ref); return Uni.createFrom().voidItem(); }
        public Uni<Void> release(String key, String scope) { results.remove(scope + "|" + key, ""); return Uni.createFrom().voidItem(); }
    }

    @Test
    void secondCallWithSameKeyReplaysResultWithoutRunningWork() {
        final var exec = new IdempotentExecutor(new MemIdempotency());
        final var runs = new AtomicInteger();
        final var first = exec.execute("k1", "reservation.create", () -> { runs.incrementAndGet(); return Uni.createFrom().item("res-42"); },
                r -> r, r -> r).await().indefinitely();
        final var second = exec.execute("k1", "reservation.create", () -> { runs.incrementAndGet(); return Uni.createFrom().item("res-99"); },
                r -> r, r -> r).await().indefinitely();
        assertThat(first).isEqualTo("res-42");
        assertThat(second).isEqualTo("res-42");
        assertThat(runs).hasValue(1);
    }

    @Test
    void failedWorkReleasesTheClaimSoRetryCanRun() {
        final var exec = new IdempotentExecutor(new MemIdempotency());
        assertThatThrownBy(() -> exec.execute("k2", "s", () -> Uni.<String>createFrom().failure(new IllegalStateException("db")), r -> r, r -> r)
                .await().indefinitely()).isInstanceOf(IllegalStateException.class);
        assertThat(exec.execute("k2", "s", () -> Uni.createFrom().item("ok"), r -> r, r -> r).await().indefinitely()).isEqualTo("ok");
    }

    @Test
    void resultPersistenceFailureRetainsClaimAndPreventsBusinessWorkFromRunningAgain() {
        final var delegate = new MemIdempotency();
        final IdempotencyStorePort failingResultStore = new IdempotencyStorePort() {
            @Override
            public Uni<IdempotencyOutcome> claim(String key, String scope) {
                return delegate.claim(key, scope);
            }

            @Override
            public Uni<Void> recordResult(String key, String scope, String ref) {
                return Uni.createFrom().failure(new IllegalStateException("idempotency store unavailable"));
            }

            @Override
            public Uni<Void> release(String key, String scope) {
                return delegate.release(key, scope);
            }
        };
        final var exec = new IdempotentExecutor(failingResultStore);
        final var runs = new AtomicInteger();

        assertThatThrownBy(() -> exec.execute("k-result-failure", "reservation.create",
                () -> {
                    runs.incrementAndGet();
                    return Uni.createFrom().item("reservation-42");
                }, r -> r, r -> r).await().indefinitely())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("idempotency store unavailable");

        // Business work succeeded, so the claim must not be released when result persistence fails.
        assertThat(delegate.results).containsKey("reservation.create|k-result-failure");
        assertThatThrownBy(() -> exec.execute("k-result-failure", "reservation.create",
                () -> {
                    runs.incrementAndGet();
                    return Uni.createFrom().item("reservation-99");
                }, r -> r, r -> r).await().indefinitely())
                .isInstanceOf(DuplicateRequestException.class);
        assertThat(runs).hasValue(1);
    }

    @Test
    void duplicateWhileFirstIsStillRunningIsRejectedNotReExecuted() {
        final var store = new MemIdempotency();
        store.claim("k3", "s").await().indefinitely(); // first attempt claimed, no result yet
        final var exec = new IdempotentExecutor(store);
        assertThatThrownBy(() -> exec.execute("k3", "s", () -> Uni.createFrom().item("x"), r -> r, r -> r).await().indefinitely())
                .isInstanceOf(DuplicateRequestException.class);
    }

    @Test
    void scopesAreIndependent() {
        final var exec = new IdempotentExecutor(new MemIdempotency());
        assertThat(exec.execute("same", "a", () -> Uni.createFrom().item("A"), r -> r, r -> r).await().indefinitely()).isEqualTo("A");
        assertThat(exec.execute("same", "b", () -> Uni.createFrom().item("B"), r -> r, r -> r).await().indefinitely()).isEqualTo("B");
    }

    @Test
    void blankKeyIsRejected() {
        final var exec = new IdempotentExecutor(new MemIdempotency());
        assertThatThrownBy(() -> exec.execute(" ", "s", () -> Uni.createFrom().item("x"), r -> r, r -> r).await().indefinitely())
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---- inbox ----

    static final class MemInbox implements InboxStorePort {
        final Map<String, InboxEntry> rows = new ConcurrentHashMap<>();
        record Claim(UUID token, Instant leaseUntil) {}
        final Map<String, Claim> claims = new ConcurrentHashMap<>();
        public Uni<InboxArrival> recordArrival(String id, String type) {
            final var fresh = InboxEntry.firstArrival(id, type);
            final var existing = rows.putIfAbsent(id, fresh);
            return Uni.createFrom().item(new InboxArrival(existing == null ? fresh : existing, existing == null));
        }
        public Uni<Boolean> alreadyHandled(String id) {
            return Uni.createFrom().item(rows.get(id) != null && rows.get(id).handled());
        }
        public Uni<Boolean> claim(String id, UUID token, Instant now, Instant until) {
            final var entry = rows.get(id);
            if (entry == null || entry.handled()) return Uni.createFrom().item(false);
            final var acquired = new java.util.concurrent.atomic.AtomicBoolean();
            claims.compute(id, (key, current) -> {
                if (current == null || !current.leaseUntil().isAfter(now)) {
                    acquired.set(true);
                    return new Claim(token, until);
                }
                return current;
            });
            return Uni.createFrom().item(acquired.get());
        }
        public Uni<Void> releaseClaim(String id, UUID token) {
            claims.computeIfPresent(id, (key, current) -> current.token().equals(token) ? null : current);
            return Uni.createFrom().voidItem();
        }
        public Uni<Boolean> markHandled(String id, UUID token) {
            final var completed = new java.util.concurrent.atomic.AtomicBoolean();
            claims.computeIfPresent(id, (key, current) -> {
                if (current.token().equals(token)) {
                    completed.set(true);
                    return null;
                }
                return current;
            });
            if (completed.get()) rows.computeIfPresent(id, (key, entry) -> entry.markHandled());
            return Uni.createFrom().item(completed.get());
        }
        public Uni<InboxEntry> findById(UUID id) {
            return Uni.createFrom().item(rows.values().stream().filter(x -> x.entryId().equals(id)).findFirst().orElse(null));
        }
    }

    @Test
    void duplicateEventIsHandledOnce() {
        final var p = new InboxProcessor(new MemInbox()); final var runs = new AtomicInteger();
        assertThat(p.process("EVT-1", "t", () -> { runs.incrementAndGet(); return Uni.createFrom().voidItem(); }).await().indefinitely()).isTrue();
        assertThat(p.process("EVT-1", "t", () -> { runs.incrementAndGet(); return Uni.createFrom().voidItem(); }).await().indefinitely()).isFalse();
        assertThat(runs).hasValue(1);
    }


    @Test
    void separateLogicalConsumersCanHandleTheSameEventIndependently() {
        final var inbox = new ConsumerScopedMemInbox();
        final var processor = new InboxProcessor(inbox);
        final var consumerARuns = new AtomicInteger();
        final var consumerBRuns = new AtomicInteger();

        assertThat(processor.process("consumer-a", "tenant:EVT-SHARED", "sample",
                () -> { consumerARuns.incrementAndGet(); return Uni.createFrom().voidItem(); }).await().indefinitely()).isTrue();
        assertThat(processor.process("consumer-a", "tenant:EVT-SHARED", "sample",
                () -> { consumerARuns.incrementAndGet(); return Uni.createFrom().voidItem(); }).await().indefinitely()).isFalse();
        assertThat(processor.process("consumer-b", "tenant:EVT-SHARED", "sample",
                () -> { consumerBRuns.incrementAndGet(); return Uni.createFrom().voidItem(); }).await().indefinitely()).isTrue();

        assertThat(consumerARuns).hasValue(1);
        assertThat(consumerBRuns).hasValue(1);
    }

    static final class ConsumerScopedMemInbox extends MemInbox {
        private String key(String consumer, String eventId) { return consumer + "|" + eventId; }
        @Override public Uni<InboxArrival> recordArrival(String consumer, String id, String type) {
            final var fresh = InboxEntry.firstArrival(id, type);
            final var existing = rows.putIfAbsent(key(consumer, id), fresh);
            return Uni.createFrom().item(new InboxArrival(existing == null ? fresh : existing, existing == null));
        }
        @Override public Uni<Boolean> claim(String consumer, String id, UUID token, Instant now, Instant until) {
            final String scoped = key(consumer, id);
            final var entry = rows.get(scoped);
            if (entry == null || entry.handled()) return Uni.createFrom().item(false);
            final var acquired = new java.util.concurrent.atomic.AtomicBoolean();
            claims.compute(scoped, (k, current) -> {
                if (current == null || !current.leaseUntil().isAfter(now)) {
                    acquired.set(true);
                    return new Claim(token, until);
                }
                return current;
            });
            return Uni.createFrom().item(acquired.get());
        }
        @Override public Uni<Void> releaseClaim(String consumer, String id, UUID token) {
            final String scoped = key(consumer, id);
            claims.computeIfPresent(scoped, (k, current) -> current.token().equals(token) ? null : current);
            return Uni.createFrom().voidItem();
        }
        @Override public Uni<Boolean> markHandled(String consumer, String id, UUID token) {
            final String scoped = key(consumer, id);
            final var completed = new java.util.concurrent.atomic.AtomicBoolean();
            claims.computeIfPresent(scoped, (k, current) -> {
                if (current.token().equals(token)) { completed.set(true); return null; }
                return current;
            });
            if (completed.get()) rows.computeIfPresent(scoped, (k, entry) -> entry.markHandled());
            return Uni.createFrom().item(completed.get());
        }
    }

    @Test
    void eventWhoseHandlerFailedCanBeClaimedAgain() {
        final var p = new InboxProcessor(new MemInbox()); final var runs = new AtomicInteger();
        assertThatThrownBy(() -> p.process("EVT-2", "t", () -> { runs.incrementAndGet(); return Uni.createFrom().failure(new IllegalStateException("x")); })
                .await().indefinitely()).isInstanceOf(IllegalStateException.class);
        assertThat(p.process("EVT-2", "t", () -> { runs.incrementAndGet(); return Uni.createFrom().voidItem(); }).await().indefinitely()).isTrue();
        assertThat(runs).hasValue(2);
    }

    @Test
    void concurrentDeliveryAcquiresOnlyOneInboxClaim() throws Exception {
        final var processor = new InboxProcessor(new MemInbox());
        final var handlerStarted = new CountDownLatch(1);
        final var releaseHandler = new CountDownLatch(1);
        final var runs = new AtomicInteger();
        final var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            final var first = pool.submit(() -> processor.process("EVT-CONCURRENT", "t", () -> {
                runs.incrementAndGet();
                handlerStarted.countDown();
                return Uni.createFrom().voidItem().invoke(() -> {
                    try {
                        if (!releaseHandler.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("test timed out");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    }
                });
            }).await().indefinitely());

            assertThat(handlerStarted.await(5, TimeUnit.SECONDS)).isTrue();
            final var second = processor.process("EVT-CONCURRENT", "t", () -> {
                runs.incrementAndGet();
                return Uni.createFrom().voidItem();
            }).await().indefinitely();
            releaseHandler.countDown();

            assertThat(first.get(5, TimeUnit.SECONDS)).isTrue();
            assertThat(second).isFalse();
            assertThat(runs).hasValue(1);
        } finally {
            releaseHandler.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void expiredClaimCanBeReacquiredAndStaleTokenCannotCompleteIt() {
        final var store = new MemInbox();
        store.recordArrival("EVT-LEASE", "t").await().indefinitely();
        final var firstToken = UUID.randomUUID();
        final var secondToken = UUID.randomUUID();
        final var now = Instant.now();

        assertThat(store.claim("EVT-LEASE", firstToken, now, now.plusSeconds(10)).await().indefinitely()).isTrue();
        assertThat(store.claim("EVT-LEASE", secondToken, now.plusSeconds(11), now.plusSeconds(21)).await().indefinitely()).isTrue();
        assertThat(store.markHandled("EVT-LEASE", firstToken).await().indefinitely()).isFalse();
        assertThat(store.markHandled("EVT-LEASE", secondToken).await().indefinitely()).isTrue();
        assertThat(store.alreadyHandled("EVT-LEASE").await().indefinitely()).isTrue();
    }

    @Test
    void completionPersistenceFailureRetainsClaimForLeaseWindow() {
        final var delegate = new MemInbox();
        final InboxStorePort failingStore = new InboxStorePort() {
            public Uni<InboxArrival> recordArrival(String id, String type) { return delegate.recordArrival(id, type); }
            public Uni<Boolean> alreadyHandled(String id) { return delegate.alreadyHandled(id); }
            public Uni<Boolean> claim(String id, UUID token, Instant now, Instant until) { return delegate.claim(id, token, now, until); }
            public Uni<Void> releaseClaim(String id, UUID token) { return delegate.releaseClaim(id, token); }
            public Uni<Boolean> markHandled(String id, UUID token) { return Uni.createFrom().failure(new IllegalStateException("store unavailable")); }
            public Uni<InboxEntry> findById(UUID id) { return delegate.findById(id); }
        };
        final var processor = new InboxProcessor(failingStore);
        final var runs = new AtomicInteger();
        assertThatThrownBy(() -> processor.process("EVT-MARK-FAIL", "t", () -> {
            runs.incrementAndGet();
            return Uni.createFrom().voidItem();
        }).await().indefinitely()).isInstanceOf(IllegalStateException.class);
        assertThat(processor.process("EVT-MARK-FAIL", "t", () -> {
            runs.incrementAndGet();
            return Uni.createFrom().voidItem();
        }).await().indefinitely()).isFalse();
        assertThat(runs).hasValue(1);
    }
}
