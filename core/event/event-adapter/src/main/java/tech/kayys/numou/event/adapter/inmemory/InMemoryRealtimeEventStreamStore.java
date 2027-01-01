package tech.kayys.numou.event.adapter.inmemory;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamEntry;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamKey;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamPosition;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamReplayBatch;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamReplayRequest;
import tech.kayys.numou.event.spi.port.RealtimeEventStreamStorePort;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Process-local replay store for standalone and modular-monolith deployments.
 *
 * <p>This adapter is intentionally volatile. It provides deterministic stream
 * sequencing and cursor semantics within one JVM, but does not survive restart,
 * coordinate multiple instances, or provide a durable transaction with business
 * persistence. Production multi-instance deployments require a durable adapter.
 */
public final class InMemoryRealtimeEventStreamStore implements RealtimeEventStreamStorePort {

    private static final class StreamState {
        private long head;
        private long earliestRetained = 1;
        private final TreeMap<Long, RealtimeEventStreamEntry> entries = new TreeMap<>();
    }

    private record CursorClaims(
            RealtimeEventStreamKey stream,
            String principalId,
            long sequence) {}

    private final Map<RealtimeEventStreamKey, StreamState> streams = new ConcurrentHashMap<>();
    private final Map<String, CursorClaims> cursors = new ConcurrentHashMap<>();

    @Override
    public Uni<Long> append(
            RealtimeEventStreamKey stream,
            EventEnvelope<? extends BusinessEvent> envelope) {
        return Uni.createFrom().item(() -> {
            Objects.requireNonNull(stream, "stream cannot be null");
            Objects.requireNonNull(envelope, "envelope cannot be null");
            if (!stream.tenantId().equals(envelope.metadata().tenantId())) {
                throw new IllegalArgumentException("event tenant does not match stream tenant");
            }
            StreamState state = streams.computeIfAbsent(stream, ignored -> new StreamState());
            synchronized (state) {
                long sequence = Math.addExact(state.head, 1);
                state.entries.put(sequence, new RealtimeEventStreamEntry(stream, sequence, envelope));
                state.head = sequence;
                return sequence;
            }
        });
    }

    @Override
    public Uni<RealtimeEventStreamReplayBatch> replay(RealtimeEventStreamReplayRequest request) {
        return Uni.createFrom().item(() -> {
            Objects.requireNonNull(request, "request cannot be null");
            StreamState state = streams.computeIfAbsent(request.stream(), ignored -> new StreamState());
            synchronized (state) {
                long head = state.head;
                long highWater = request.replayHighWaterSequence() == null
                        ? head : request.replayHighWaterSequence();
                long after = request.after().sequence();

                if (highWater > head || after > highWater) {
                    return failed(RealtimeEventStreamReplayBatch.Status.POSITION_INVALID,
                            state, head, highWater, after);
                }

                String suppliedCursor = request.after().cursor();
                if (suppliedCursor != null) {
                    CursorClaims claims = cursors.get(suppliedCursor);
                    if (claims == null
                            || !claims.stream().equals(request.stream())
                            || !claims.principalId().equals(request.principalId())
                            || claims.sequence() != after) {
                        return failed(RealtimeEventStreamReplayBatch.Status.CURSOR_INVALID,
                                state, head, highWater, after);
                    }
                }

                if (after < state.earliestRetained - 1) {
                    return failed(RealtimeEventStreamReplayBatch.Status.CURSOR_EXPIRED,
                            state, head, highWater, after);
                }

                List<RealtimeEventStreamEntry> page = new ArrayList<>();
                for (RealtimeEventStreamEntry entry
                        : state.entries.tailMap(after, false).values()) {
                    if (entry.sequence() > highWater || page.size() >= request.limit()) break;
                    page.add(entry);
                }

                long replayedThrough = page.isEmpty()
                        ? after : page.get(page.size() - 1).sequence();
                boolean complete = replayedThrough >= highWater;
                String cursor = UUID.randomUUID().toString();
                cursors.put(cursor, new CursorClaims(
                        request.stream(), request.principalId(), replayedThrough));

                return new RealtimeEventStreamReplayBatch(
                        RealtimeEventStreamReplayBatch.Status.AVAILABLE,
                        page,
                        highWater,
                        replayedThrough,
                        head,
                        state.earliestRetained,
                        complete,
                        new RealtimeEventStreamPosition(replayedThrough, cursor));
            }
        });
    }

    private RealtimeEventStreamReplayBatch failed(
            RealtimeEventStreamReplayBatch.Status status,
            StreamState state,
            long head,
            long highWater,
            long after) {
        return new RealtimeEventStreamReplayBatch(
                status,
                List.of(),
                Math.min(after, Math.min(highWater, head)),
                Math.min(after, Math.min(highWater, head)),
                head,
                state.earliestRetained,
                false,
                new RealtimeEventStreamPosition(after, null));
    }

    @Override
    public Uni<Void> retainFrom(RealtimeEventStreamKey stream, long earliestAvailableSequence) {
        return Uni.createFrom().item(() -> {
            Objects.requireNonNull(stream, "stream cannot be null");
            if (earliestAvailableSequence < 1) {
                throw new IllegalArgumentException("earliestAvailableSequence must be positive");
            }
            StreamState state = streams.computeIfAbsent(stream, ignored -> new StreamState());
            synchronized (state) {
                if (earliestAvailableSequence > state.head + 1) {
                    throw new IllegalArgumentException("retention floor cannot exceed stream head + 1");
                }
                state.earliestRetained = Math.max(state.earliestRetained, earliestAvailableSequence);
                state.entries.headMap(state.earliestRetained, false).clear();
                long minimumValidCursorSequence = state.earliestRetained - 1;
                cursors.entrySet().removeIf(entry ->
                        entry.getValue().stream().equals(stream)
                                && entry.getValue().sequence() < minimumValidCursorSequence);
                return Boolean.TRUE;
            }
        }).replaceWithVoid();
    }

    @Override
    public Uni<Long> streamHead(RealtimeEventStreamKey stream) {
        return Uni.createFrom().item(() -> {
            Objects.requireNonNull(stream, "stream cannot be null");
            StreamState state = streams.get(stream);
            if (state == null) return 0L;
            synchronized (state) {
                return state.head;
            }
        });
    }
}
