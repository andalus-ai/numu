package tech.kayys.numou.event.domain.stream;

import java.util.List;
import java.util.Objects;

/** Immutable replay page with an explicit fixed high-water barrier. */
public record RealtimeEventStreamReplayBatch(
        Status status,
        List<RealtimeEventStreamEntry> entries,
        long replayHighWaterSequence,
        long replayedThroughSequence,
        long streamHeadSequence,
        long earliestRetainedSequence,
        boolean complete,
        RealtimeEventStreamPosition nextPosition) {

    public enum Status {
        AVAILABLE,
        CURSOR_INVALID,
        CURSOR_EXPIRED,
        RETENTION_GAP,
        UNSUPPORTED,
        POSITION_INVALID
    }

    public RealtimeEventStreamReplayBatch {
        Objects.requireNonNull(status, "status cannot be null");
        entries = List.copyOf(Objects.requireNonNull(entries, "entries cannot be null"));
        Objects.requireNonNull(nextPosition, "nextPosition cannot be null");
        if (replayHighWaterSequence < 0 || replayedThroughSequence < 0
                || streamHeadSequence < 0 || earliestRetainedSequence < 1) {
            throw new IllegalArgumentException("replay sequence metadata is invalid");
        }
        if (status == Status.AVAILABLE) {
            if (replayHighWaterSequence > streamHeadSequence
                    || replayedThroughSequence > replayHighWaterSequence) {
                throw new IllegalArgumentException("replay positions exceed the captured high-water mark");
            }
            if (complete != (replayedThroughSequence >= replayHighWaterSequence)) {
                throw new IllegalArgumentException("complete must reflect the replay high-water barrier");
            }
        } else if (!entries.isEmpty() || complete) {
            throw new IllegalArgumentException("failed recovery cannot contain replay entries");
        }
    }
}
