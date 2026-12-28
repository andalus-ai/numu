package tech.kayys.numou.runtime.tenant;

import java.time.Instant;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Bounded request to a privileged, workload-owned tenant work source.
 * The cursor is opaque and must be returned unchanged by the caller.
 */
public record TenantWorkQuery(Instant asOf, int pageSize, Set<String> workloadTypes, String cursor) {
    public static final int MAX_PAGE_SIZE = 500;
    public static final int MAX_WORKLOAD_TYPES = 100;
    public static final int MAX_CURSOR_LENGTH = 4096;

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
    }
}
