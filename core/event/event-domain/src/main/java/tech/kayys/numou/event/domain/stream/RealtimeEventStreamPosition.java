package tech.kayys.numou.event.domain.stream;

/** Consumer-committed position plus an optional opaque, scope-bound cursor. */
public record RealtimeEventStreamPosition(long sequence, String cursor) {
    public RealtimeEventStreamPosition {
        if (sequence < 0) throw new IllegalArgumentException("sequence cannot be negative");
        if (cursor != null && cursor.isBlank()) {
            throw new IllegalArgumentException("cursor cannot be blank");
        }
    }
}
