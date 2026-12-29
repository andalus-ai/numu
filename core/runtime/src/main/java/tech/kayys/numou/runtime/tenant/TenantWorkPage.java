package tech.kayys.numou.runtime.tenant;

import java.util.List;
import java.util.Objects;

/**
 * One bounded page from a source-defined consistent discovery snapshot.
 * The next cursor is opaque and must encode/retain the same snapshot boundary.
 */
public record TenantWorkPage(List<TenantWorkCandidate> candidates, String snapshotRevision, String nextCursor) {
    public TenantWorkPage {
        Objects.requireNonNull(candidates, "Candidates are required");
        candidates = List.copyOf(candidates);
        if (candidates.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Candidates must not contain null entries");
        }
        if (snapshotRevision == null || snapshotRevision.isBlank()) {
            throw new IllegalArgumentException("Snapshot revision must not be blank");
        }
        snapshotRevision = snapshotRevision.trim();
        if (nextCursor != null && nextCursor.isBlank()) {
            throw new IllegalArgumentException("Next cursor must be null or non-blank");
        }
        if (candidates.isEmpty() && nextCursor != null) {
            throw new IllegalArgumentException("An empty page must not advance the cursor");
        }
        if (nextCursor != null && nextCursor.length() > TenantWorkQuery.MAX_CURSOR_LENGTH) {
            throw new IllegalArgumentException("Next cursor exceeds the maximum length");
        }
    }
}
