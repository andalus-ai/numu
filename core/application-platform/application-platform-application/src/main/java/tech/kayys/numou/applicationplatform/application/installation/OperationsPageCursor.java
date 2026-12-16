package tech.kayys.numou.applicationplatform.application.installation;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Typed keyset cursor for operator inspection. Use history() for revision-ordered
 * transitions and chronological() for timestamp/UUID ordered operational records.
 * Cursors are tenant/query scoped by the calling API and must not be reused across queries.
 */
public record OperationsPageCursor(Instant occurredAt, UUID id, Long revision) {
    public OperationsPageCursor {
        if (id == null || ((occurredAt == null) == (revision == null)))
            throw new IllegalArgumentException("cursor requires an id and exactly one ordering key");
        if (revision != null && revision < 1)
            throw new IllegalArgumentException("revision must be positive");
    }

    public static OperationsPageCursor history(long revision, UUID eventId) {
        return new OperationsPageCursor(null, Objects.requireNonNull(eventId, "eventId"), revision);
    }

    public static OperationsPageCursor chronological(Instant occurredAt, UUID id) {
        return new OperationsPageCursor(Objects.requireNonNull(occurredAt, "occurredAt"),
                Objects.requireNonNull(id, "id"), null);
    }

    public boolean isHistoryCursor() { return revision != null; }
}
