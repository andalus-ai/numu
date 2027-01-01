package tech.kayys.numou.event.adapter;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.adapter.inmemory.InMemoryRealtimeEventStreamStore;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.identifier.CorrelationId;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamKey;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamPosition;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamReplayBatch;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamReplayRequest;
import tech.kayys.numou.event.domain.valueobject.EventMetadata;
import tech.kayys.numou.event.domain.valueobject.EventVersion;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryRealtimeEventStreamStoreTest {

    private record TestEvent(String value) implements BusinessEvent {
        @Override public String eventType() { return "test.changed"; }
        @Override public EventVersion eventVersion() { return EventVersion.of(1, 0); }
    }

    private final InMemoryRealtimeEventStreamStore store =
            new InMemoryRealtimeEventStreamStore();
    private final UUID tenant = UUID.randomUUID();
    private final RealtimeEventStreamKey stream =
            new RealtimeEventStreamKey(tenant, "test.changed");
    private final String principal = "principal-a";

    private EventEnvelope<TestEvent> event(String value) {
        return EventEnvelope.of(
                new EventMetadata(
                        tech.kayys.numou.event.domain.identifier.EventId.generate(),
                        CorrelationId.generate(),
                        null,
                        tenant,
                        null,
                        principal,
                        Instant.now().toString(),
                        null),
                new TestEvent(value));
    }

    private RealtimeEventStreamReplayRequest request(
            RealtimeEventStreamPosition after, Long highWater, int limit) {
        return new RealtimeEventStreamReplayRequest(
                stream, principal, after, highWater, limit);
    }

    private RealtimeEventStreamReplayBatch replay(
            RealtimeEventStreamReplayRequest request) {
        return store.replay(request).await().atMost(Duration.ofSeconds(2));
    }

    @Test
    void assignsContiguousPositiveSequencesWithinEachTenantStream() {
        assertThat(store.append(stream, event("one")).await().atMost(Duration.ofSeconds(2)))
                .isEqualTo(1);
        assertThat(store.append(stream, event("two")).await().atMost(Duration.ofSeconds(2)))
                .isEqualTo(2);

        RealtimeEventStreamKey otherStream =
                new RealtimeEventStreamKey(tenant, "other.stream");
        assertThat(store.append(otherStream, eventFor(tenant, "other"))
                .await().atMost(Duration.ofSeconds(2))).isEqualTo(1);
    }

    @Test
    void concurrentAppendsProduceOneContiguousSequenceSpace() {
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<CompletableFuture<Long>> writes = new ArrayList<>();
            for (int i = 0; i < 64; i++) {
                final int index = i;
                writes.add(CompletableFuture.supplyAsync(
                        () -> store.append(stream, event("parallel-" + index))
                                .await().atMost(Duration.ofSeconds(5)),
                        executor));
            }
            List<Long> sequences = writes.stream()
                    .map(CompletableFuture::join)
                    .sorted()
                    .toList();
            assertThat(sequences).containsExactlyElementsOf(
                    java.util.stream.LongStream.rangeClosed(1, 64).boxed().toList());
            assertThat(store.streamHead(stream).await().atMost(Duration.ofSeconds(2)))
                    .isEqualTo(64);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void pagesReplayAgainstOneFixedHighWaterMark() {
        store.append(stream, event("one")).await().atMost(Duration.ofSeconds(2));
        store.append(stream, event("two")).await().atMost(Duration.ofSeconds(2));

        RealtimeEventStreamReplayBatch first =
                replay(request(new RealtimeEventStreamPosition(0, null), null, 1));
        assertThat(first.status()).isEqualTo(RealtimeEventStreamReplayBatch.Status.AVAILABLE);
        assertThat(first.entries()).extracting(entry -> entry.sequence()).containsExactly(1L);
        assertThat(first.replayHighWaterSequence()).isEqualTo(2);
        assertThat(first.complete()).isFalse();

        store.append(stream, event("three")).await().atMost(Duration.ofSeconds(2));
        RealtimeEventStreamReplayBatch second =
                replay(request(first.nextPosition(), first.replayHighWaterSequence(), 10));
        assertThat(second.entries()).extracting(entry -> entry.sequence()).containsExactly(2L);
        assertThat(second.streamHeadSequence()).isEqualTo(3);
        assertThat(second.replayedThroughSequence()).isEqualTo(2);
        assertThat(second.complete()).isTrue();
    }

    @Test
    void resumeCursorIsBoundToTenantStreamPrincipalAndSequence() {
        store.append(stream, event("one")).await().atMost(Duration.ofSeconds(2));
        RealtimeEventStreamReplayBatch initial =
                replay(request(new RealtimeEventStreamPosition(0, null), null, 10));

        RealtimeEventStreamReplayRequest otherPrincipal =
                new RealtimeEventStreamReplayRequest(
                        stream, "principal-b", initial.nextPosition(),
                        initial.replayHighWaterSequence(), 10);
        assertThat(replay(otherPrincipal).status())
                .isEqualTo(RealtimeEventStreamReplayBatch.Status.CURSOR_INVALID);

        RealtimeEventStreamReplayRequest mismatchedSequence =
                request(new RealtimeEventStreamPosition(
                        0,
                        initial.nextPosition().cursor()), initial.replayHighWaterSequence(), 10);
        assertThat(replay(mismatchedSequence).status())
                .isEqualTo(RealtimeEventStreamReplayBatch.Status.CURSOR_INVALID);
    }

    @Test
    void reportsRetentionGapInsteadOfSilentlyStartingLiveOnly() {
        store.append(stream, event("one")).await().atMost(Duration.ofSeconds(2));
        store.append(stream, event("two")).await().atMost(Duration.ofSeconds(2));
        store.retainFrom(stream, 2).await().atMost(Duration.ofSeconds(2));

        RealtimeEventStreamReplayBatch result =
                replay(request(new RealtimeEventStreamPosition(0, null), null, 10));
        assertThat(result.status())
                .isEqualTo(RealtimeEventStreamReplayBatch.Status.RETENTION_GAP);
        assertThat(result.entries()).isEmpty();
    }

    @Test
    void reportsExpiredCursorWhenItsCommittedHistoryIsPruned() {
        store.append(stream, event("one")).await().atMost(Duration.ofSeconds(2));
        store.append(stream, event("two")).await().atMost(Duration.ofSeconds(2));
        RealtimeEventStreamReplayBatch first =
                replay(request(new RealtimeEventStreamPosition(0, null), null, 1));
        store.retainFrom(stream, 3).await().atMost(Duration.ofSeconds(2));

        RealtimeEventStreamReplayBatch result =
                replay(request(first.nextPosition(), first.replayHighWaterSequence(), 10));
        assertThat(result.status())
                .isEqualTo(RealtimeEventStreamReplayBatch.Status.CURSOR_EXPIRED);
        assertThat(result.entries()).isEmpty();
    }

    @Test
    void rejectsResumePositionAheadOfCapturedHead() {
        RealtimeEventStreamReplayBatch result =
                replay(request(new RealtimeEventStreamPosition(2, null), null, 10));
        assertThat(result.status())
                .isEqualTo(RealtimeEventStreamReplayBatch.Status.POSITION_INVALID);
    }

    @Test
    void rejectsEventFromDifferentTenant() {
        EventEnvelope<TestEvent> foreign = eventFor(UUID.randomUUID(), "foreign");
        assertThatThrownBy(() -> store.append(stream, foreign)
                .await().atMost(Duration.ofSeconds(2)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reportsIndependentStreamHeads() {
        assertThat(store.streamHead(stream).await().atMost(Duration.ofSeconds(2))).isZero();
        store.append(stream, event("one")).await().atMost(Duration.ofSeconds(2));
        assertThat(store.streamHead(stream).await().atMost(Duration.ofSeconds(2))).isEqualTo(1);
        assertThat(store.streamHead(new RealtimeEventStreamKey(UUID.randomUUID(), "test.changed"))
                .await().atMost(Duration.ofSeconds(2))).isZero();
    }

    private EventEnvelope<TestEvent> eventFor(UUID eventTenant, String value) {
        return EventEnvelope.of(
                new EventMetadata(
                        tech.kayys.numou.event.domain.identifier.EventId.generate(),
                        CorrelationId.generate(),
                        null,
                        eventTenant,
                        null,
                        principal,
                        Instant.now().toString(),
                        null),
                new TestEvent(value));
    }
}
