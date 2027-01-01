package tech.kayys.numou.event.domain.stream;

import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;

import java.util.Objects;

/** One immutable, positively sequenced event in a tenant-qualified stream. */
public record RealtimeEventStreamEntry(
        RealtimeEventStreamKey stream,
        long sequence,
        EventEnvelope<? extends BusinessEvent> envelope) {
    public RealtimeEventStreamEntry {
        Objects.requireNonNull(stream, "stream cannot be null");
        Objects.requireNonNull(envelope, "envelope cannot be null");
        if (sequence < 1) throw new IllegalArgumentException("sequence must be positive");
        if (!stream.tenantId().equals(envelope.metadata().tenantId())) {
            throw new IllegalArgumentException("event tenant does not match stream tenant");
        }
    }
}
