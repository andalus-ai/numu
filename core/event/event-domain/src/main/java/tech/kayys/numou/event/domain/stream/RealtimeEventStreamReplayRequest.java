package tech.kayys.numou.event.domain.stream;

import java.util.Objects;

/**
 * A bounded replay page. The first request captures the stream high-water mark;
 * subsequent pages carry that same high-water mark to make replay finite.
 */
public record RealtimeEventStreamReplayRequest(
        RealtimeEventStreamKey stream,
        String principalId,
        RealtimeEventStreamPosition after,
        Long replayHighWaterSequence,
        int limit) {
    public RealtimeEventStreamReplayRequest {
        Objects.requireNonNull(stream, "stream cannot be null");
        Objects.requireNonNull(principalId, "principalId cannot be null");
        Objects.requireNonNull(after, "after cannot be null");
        if (principalId.isBlank() || principalId.length() > 256) {
            throw new IllegalArgumentException("principalId must contain 1..256 characters");
        }
        if (replayHighWaterSequence != null && replayHighWaterSequence < 0) {
            throw new IllegalArgumentException("replay high-water sequence cannot be negative");
        }
        if (limit < 1 || limit > 10_000) {
            throw new IllegalArgumentException("limit must be between 1 and 10000");
        }
    }
}
