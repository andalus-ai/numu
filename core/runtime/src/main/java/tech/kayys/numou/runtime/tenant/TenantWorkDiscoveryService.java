package tech.kayys.numou.runtime.tenant;

import java.util.HashSet;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Validates the shape and query bounds of a page returned by a trusted work source.
 * It does not authorize candidates; TenantExecutionContextProvider remains responsible
 * for live tenant/workload authorization immediately before execution.
 */
public final class TenantWorkDiscoveryService {
    private final TenantWorkSource source;

    public TenantWorkDiscoveryService(TenantWorkSource source) {
        this.source = Objects.requireNonNull(source, "Work source is required");
    }

    public CompletionStage<TenantWorkPage> fetchNext(TenantWorkQuery query) {
        Objects.requireNonNull(query, "Work query is required");
        final CompletionStage<TenantWorkPage> result;
        try {
            result = Objects.requireNonNull(source.fetchNext(query),
                    "Work source returned a null completion stage");
        } catch (Throwable failure) {
            return CompletableFuture.failedFuture(failure);
        }
        return result.thenApply(page -> validate(query, page));
    }

    private static TenantWorkPage validate(TenantWorkQuery query, TenantWorkPage page) {
        Objects.requireNonNull(page, "Work source returned no page");
        if (page.candidates().size() > query.pageSize()) {
            throw new IllegalStateException("Work source exceeded the requested page size");
        }
        if (query.cursor() != null && query.cursor().equals(page.nextCursor())) {
            throw new IllegalStateException("Work source returned a non-advancing cursor");
        }
        if (query.snapshotRevision() != null
                && !query.snapshotRevision().equals(page.snapshotRevision())) {
            throw new IllegalStateException("Work source changed the discovery snapshot between pages");
        }
        record CandidateIdentity(tech.kayys.numou.foundation.domain.tenant.TenantId tenantId,
                                  String workloadType, String workItemId) { }
        var identities = new HashSet<CandidateIdentity>();
        for (TenantWorkCandidate candidate : page.candidates()) {
            if (!query.workloadTypes().contains(candidate.workloadType())) {
                throw new SecurityException("Work source returned a workload outside the requested scope");
            }
            if (candidate.dueAt().isAfter(query.asOf()) || !candidate.expiresAt().isAfter(query.asOf())) {
                throw new IllegalStateException("Work source returned work outside the requested time window");
            }
            var identity = new CandidateIdentity(candidate.tenantId(), candidate.workloadType(), candidate.workItemId());
            if (!identities.add(identity)) {
                throw new IllegalStateException("Work source returned a duplicate candidate");
            }
        }
        return page;
    }
}
