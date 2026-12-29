package tech.kayys.numou.runtime.tenant;

import java.time.Instant;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Bounded request to a privileged, workload-owned tenant work source.
 * The cursor is opaque and must be returned unchanged by the caller. Continuation
 * requests also carry the exact snapshot revision returned by the preceding page.
 */
public record TenantWorkQuery(Instant asOf, int pageSize, Set<String> workloadTypes,
                              String cursor, String snapshotRevision) {
    public static final int MAX_PAGE_SIZE = 500;
    public static final int MAX_WORKLOAD_TYPES = 100;
    public static final int MAX_CURSOR_LENGTH = 4096;
    public static final int MAX_SNAPSHOT_REVISION_LENGTH = 256;

    /** Compatibility constructor for an initial page request. */
    public TenantWorkQuery(Instant asOf, int pageSize, Set<String> workloadTypes, String cursor) {
        this(asOf, pageSize, workloadTypes, cursor, null);
    }

    public TenantWorkQuery {
        Objects.requireNonNull(asOf, "As-of instant is required");
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Objects.requireNonNull(workloadTypes, "Workload types are required");
        if (workloadTypes.isEmpty() || workloadTypes.size() > MAX_WORKLOAD_TYPES) {
            throw new IllegalArgumentException("Workload types must contain between 1 and "
                    + MAX_WORKLOAD_TYPES + " entries");
        }
        var normalized = new TreeSet<String>();
        for (String workloadType : workloadTypes) {
            if (workloadType == null || workloadType.isBlank()) {
                throw new IllegalArgumentException("Workload type must not be blank");
            }
            normalized.add(workloadType.trim());
        }
        if (normalized.size() != workloadTypes.size()) {
            throw new IllegalArgumentException("Workload types must be unique after normalization");
        }
        workloadTypes = Collections.unmodifiableSet(normalized);
        if (cursor != null && (cursor.isBlank() || cursor.length() > MAX_CURSOR_LENGTH)) {
            throw new IllegalArgumentException("Cursor must be non-blank and at most "
                    + MAX_CURSOR_LENGTH + " characters");
        }
        if (snapshotRevision != null && (snapshotRevision.isBlank()
                || snapshotRevision.length() > MAX_SNAPSHOT_REVISION_LENGTH)) {
            throw new IllegalArgumentException("Snapshot revision must be non-blank and at most "
                    + MAX_SNAPSHOT_REVISION_LENGTH + " characters");
        }
        if ((cursor == null) != (snapshotRevision == null)) {
            throw new IllegalArgumentException("Cursor and snapshot revision must be supplied together");
        }
    }

    /** Build the next request without allowing callers to change the original snapshot scope. */
    public TenantWorkQuery nextPage(TenantWorkPage page) {
        Objects.requireNonNull(page, "Page is required");
        if (cursor != null && !Objects.equals(snapshotRevision, page.snapshotRevision())) {
            throw new IllegalArgumentException("Page belongs to a different discovery snapshot");
        }
        if (page.nextCursor() == null) {
            throw new IllegalArgumentException("The discovery page is terminal");
        }
        return new TenantWorkQuery(asOf, pageSize, workloadTypes,
                page.nextCursor(), page.snapshotRevision());
    }
}
