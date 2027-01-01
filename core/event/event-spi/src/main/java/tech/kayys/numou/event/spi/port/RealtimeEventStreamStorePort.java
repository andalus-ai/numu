package tech.kayys.numou.event.spi.port;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamKey;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamPosition;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamReplayBatch;
import tech.kayys.numou.event.domain.stream.RealtimeEventStreamReplayRequest;

/**
 * Storage contract for resumable tenant-qualified realtime streams.
 *
 * <p>Implementations assign contiguous positive sequence numbers atomically
 * with durable append. Replay captures a fixed high-water mark and pages only
 * through that mark. Authorization is performed before this port is called;
 * principalId is used to scope opaque resume cursors, not to authorize access.
 *
 * <p>This port does not itself provide the live-buffer/replay handoff. A
 * subscription coordinator must register live buffering before reading the
 * first page and release buffered events only after the final page/barrier.
 */
public interface RealtimeEventStreamStorePort {

    /** Appends an event and atomically assigns its next stream sequence. */
    Uni<Long> append(
            RealtimeEventStreamKey stream,
            EventEnvelope<? extends BusinessEvent> envelope);

    /** Reads one bounded page against a stable high-water mark. */
    Uni<RealtimeEventStreamReplayBatch> replay(RealtimeEventStreamReplayRequest request);

    /** Retains events at or after the supplied positive sequence. */
    Uni<Void> retainFrom(RealtimeEventStreamKey stream, long earliestAvailableSequence);

    /** Returns the current stream head (zero when the stream has no events). */
    Uni<Long> streamHead(RealtimeEventStreamKey stream);
}
