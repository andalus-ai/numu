package tech.kayys.numou.runtime.tenant;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantWorkDiscoveryServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");

    @Test
    void acceptsBoundedPageWithinRequestedWorkloadAndTimeScope() {
        var candidate = candidate("artifact-reconciliation", "item-1");
        var page = new TenantWorkPage(List.of(candidate), "snapshot-42", "opaque-next");
        var service = new TenantWorkDiscoveryService(query -> CompletableFuture.completedFuture(page));

        assertThat(service.fetchNext(query(10, null)).toCompletableFuture().join()).isSameAs(page);
    }

    @Test
    void rejectsPageLargerThanRequestedBound() {
        var page = new TenantWorkPage(List.of(
                candidate("artifact-reconciliation", "item-1"),
                candidate("artifact-reconciliation", "item-2")), "snapshot-42", null);
        var service = new TenantWorkDiscoveryService(query -> CompletableFuture.completedFuture(page));

        assertThatThrownBy(() -> service.fetchNext(query(1, null)).toCompletableFuture().join())
                .hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsWorkloadOutsideExplicitAllowlist() {
        var page = new TenantWorkPage(List.of(candidate("billing-close", "item-1")), "snapshot-42", null);
        var service = new TenantWorkDiscoveryService(query -> CompletableFuture.completedFuture(page));

        assertThatThrownBy(() -> service.fetchNext(query(10, null)).toCompletableFuture().join())
                .hasRootCauseInstanceOf(SecurityException.class);
    }

    @Test
    void rejectsNotDueOrExpiredCandidates() {
        var notDue = new TenantWorkCandidate(TenantId.generate(), "artifact-reconciliation", "item-1",
                NOW.plusSeconds(1), NOW.plusSeconds(60), "row-1");
        var expired = new TenantWorkCandidate(TenantId.generate(), "artifact-reconciliation", "item-2",
                NOW.minusSeconds(10), NOW, "row-2");
        var service = new TenantWorkDiscoveryService(query -> CompletableFuture.completedFuture(
                new TenantWorkPage(List.of(notDue), "snapshot-42", null)));

        assertThatThrownBy(() -> service.fetchNext(query(10, null)).toCompletableFuture().join())
                .hasRootCauseInstanceOf(IllegalStateException.class);
        var expiredService = new TenantWorkDiscoveryService(query -> CompletableFuture.completedFuture(
                new TenantWorkPage(List.of(expired), "snapshot-42", null)));
        assertThatThrownBy(() -> expiredService.fetchNext(query(10, null)).toCompletableFuture().join())
                .hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsNonAdvancingCursorAndDuplicateCandidates() {
        var sameCursorService = new TenantWorkDiscoveryService(query -> CompletableFuture.completedFuture(
                new TenantWorkPage(List.of(candidate("artifact-reconciliation", "item-1")),
                        "snapshot-42", query.cursor())));
        assertThatThrownBy(() -> sameCursorService.fetchNext(query(10, "cursor-1"))
                .toCompletableFuture().join()).hasRootCauseInstanceOf(IllegalStateException.class);

        var duplicate = candidate("artifact-reconciliation", "item-1");
        var duplicateService = new TenantWorkDiscoveryService(query -> CompletableFuture.completedFuture(
                new TenantWorkPage(List.of(duplicate, duplicate), "snapshot-42", null)));
        assertThatThrownBy(() -> duplicateService.fetchNext(query(10, null))
                .toCompletableFuture().join()).hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsSnapshotRevisionChangesAcrossContinuationPages() {
        var service = new TenantWorkDiscoveryService(query -> CompletableFuture.completedFuture(
                new TenantWorkPage(List.of(candidate("artifact-reconciliation", "item-2")),
                        "snapshot-43", null)));
        var continuation = query(10, "cursor-1", "snapshot-42");

        assertThatThrownBy(() -> service.fetchNext(continuation).toCompletableFuture().join())
                .hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void nextPagePreservesOriginalQueryScopeAndSnapshotRevision() {
        var initial = query(25, null);
        var firstPage = new TenantWorkPage(List.of(candidate("artifact-reconciliation", "item-1")),
                "snapshot-42", "opaque-cursor");

        var next = initial.nextPage(firstPage);

        assertThat(next.asOf()).isEqualTo(initial.asOf());
        assertThat(next.pageSize()).isEqualTo(initial.pageSize());
        assertThat(next.workloadTypes()).isEqualTo(initial.workloadTypes());
        assertThat(next.cursor()).isEqualTo("opaque-cursor");
        assertThat(next.snapshotRevision()).isEqualTo("snapshot-42");
        assertThatThrownBy(() -> next.nextPage(new TenantWorkPage(List.of(), "snapshot-43", null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void queryEnforcesPageAndWorkloadBoundsAndNormalizesWorkloadNames() {
        var query = new TenantWorkQuery(NOW, 10, Set.of(" artifact-reconciliation "), null);
        assertThat(query.workloadTypes()).containsExactly("artifact-reconciliation");
        assertThatThrownBy(() -> new TenantWorkQuery(NOW, 0, Set.of("artifact-reconciliation"), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TenantWorkQuery(NOW, 10, Set.of(), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TenantWorkQuery(NOW, 10,
                Set.of("artifact-reconciliation"), "cursor-without-snapshot"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static TenantWorkQuery query(int pageSize, String cursor) {
        return query(pageSize, cursor, cursor == null ? null : "snapshot-42");
    }

    private static TenantWorkQuery query(int pageSize, String cursor, String snapshotRevision) {
        return new TenantWorkQuery(NOW, pageSize, Set.of("artifact-reconciliation"), cursor, snapshotRevision);
    }

    private static TenantWorkCandidate candidate(String workloadType, String itemId) {
        return new TenantWorkCandidate(TenantId.generate(), workloadType, itemId,
                NOW.minusSeconds(10), NOW.plusSeconds(60), "row-revision-1");
    }
}
