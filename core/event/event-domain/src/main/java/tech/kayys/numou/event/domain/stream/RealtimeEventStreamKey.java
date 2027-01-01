package tech.kayys.numou.event.domain.stream;

import java.util.Objects;
import java.util.UUID;

/** Tenant-qualified logical stream identity; never an authorization grant. */
public record RealtimeEventStreamKey(UUID tenantId, String streamKey) {
    public RealtimeEventStreamKey {
        Objects.requireNonNull(tenantId, "tenantId cannot be null");
        Objects.requireNonNull(streamKey, "streamKey cannot be null");
        if (streamKey.isBlank() || streamKey.length() > 256) {
            throw new IllegalArgumentException("streamKey must contain 1..256 characters");
        }
    }
}
