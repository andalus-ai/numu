package tech.kayys.numou.runtime.tenant;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantWorkExecutionServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void executesInMatchingScopeAndClosesAfterCompletion() {
        TenantId tenant = TenantId.generate();
        AtomicBoolean closed = new AtomicBoolean();
        AtomicReference<TenantWorkCandidate> executed = new AtomicReference<>();
        TenantExecutionContext context = context(tenant, NOW.plusSeconds(30), closed);
        TenantWorkExecutionService service = new TenantWorkExecutionService(
                candidate -> CompletableFuture.completedFuture(context),
                (candidate, scope) -> {
                    executed.set(candidate);
                    assertThat(scope).isSameAs(context);
                    return CompletableFuture.completedFuture(null);
                }, CLOCK);

        service.execute(candidate(tenant)).toCompletableFuture().join();
        assertThat(executed.get()).isNotNull();
        assertThat(closed).isTrue();
    }

    @Test
    void rejectsMismatchedTenantAndClosesScopeWithoutCallingHandler() {
        TenantId expected = TenantId.generate();
        AtomicBoolean closed = new AtomicBoolean();
        AtomicBoolean handlerCalled = new AtomicBoolean();
        TenantExecutionContext wrong = context(TenantId.generate(), NOW.plusSeconds(30), closed);
        TenantWorkExecutionService service = new TenantWorkExecutionService(
                candidate -> CompletableFuture.completedFuture(wrong),
                (candidate, scope) -> { handlerCalled.set(true); return CompletableFuture.completedFuture(null); },
                CLOCK);

        assertThatThrownBy(() -> service.execute(candidate(expected)).toCompletableFuture().join())
                .isInstanceOf(CompletionException.class).hasCauseInstanceOf(SecurityException.class);
        assertThat(handlerCalled).isFalse();
        assertThat(closed).isTrue();
    }

    @Test
    void closesScopeWhenHandlerFailsAndPreservesFailure() {
        TenantId tenant = TenantId.generate();
        AtomicBoolean closed = new AtomicBoolean();
        IllegalStateException failure = new IllegalStateException("handler failed");
        TenantWorkExecutionService service = new TenantWorkExecutionService(
                candidate -> CompletableFuture.completedFuture(context(tenant, NOW.plusSeconds(30), closed)),
                (candidate, scope) -> CompletableFuture.failedFuture(failure), CLOCK);

        assertThatThrownBy(() -> service.execute(candidate(tenant)).toCompletableFuture().join())
                .isInstanceOf(CompletionException.class).hasCause(failure);
        assertThat(closed).isTrue();
    }

    @Test
    void rejectsNotDueAndExpiredCandidatesBeforeOpeningScope() {
        TenantId tenant = TenantId.generate();
        AtomicBoolean opened = new AtomicBoolean();
        TenantWorkExecutionService service = new TenantWorkExecutionService(
                candidate -> { opened.set(true); return CompletableFuture.completedFuture(
                        context(tenant, NOW.plusSeconds(30), new AtomicBoolean())); },
                (candidate, scope) -> CompletableFuture.completedFuture(null), CLOCK);

        assertThatThrownBy(() -> service.execute(candidate(tenant, NOW.plusSeconds(1), NOW.plusSeconds(30))
                ).toCompletableFuture().join()).isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.execute(candidate(tenant, NOW.minusSeconds(30), NOW))
                .toCompletableFuture().join()).isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(IllegalArgumentException.class);
        assertThat(opened).isFalse();
    }

    @Test
    void rejectsExpiredContextAndStillClosesIt() {
        TenantId tenant = TenantId.generate();
        AtomicBoolean closed = new AtomicBoolean();
        TenantWorkExecutionService service = new TenantWorkExecutionService(
                candidate -> CompletableFuture.completedFuture(context(tenant, NOW, closed)),
                (candidate, scope) -> CompletableFuture.completedFuture(null), CLOCK);

        assertThatThrownBy(() -> service.execute(candidate(tenant)).toCompletableFuture().join())
                .isInstanceOf(CompletionException.class).hasCauseInstanceOf(SecurityException.class);
        assertThat(closed).isTrue();
    }

    @Test
    void keepsScopeOpenUntilAsynchronousHandlerCompletes() {
        TenantId tenant = TenantId.generate();
        AtomicBoolean closed = new AtomicBoolean();
        CompletableFuture<Void> handlerCompletion = new CompletableFuture<>();
        TenantWorkExecutionService service = new TenantWorkExecutionService(
                candidate -> CompletableFuture.completedFuture(context(tenant, NOW.plusSeconds(30), closed)),
                (candidate, scope) -> handlerCompletion, CLOCK);

        var execution = service.execute(candidate(tenant)).toCompletableFuture();
        assertThat(execution.isDone()).isFalse();
        assertThat(closed).isFalse();

        handlerCompletion.complete(null);
        execution.join();
        assertThat(closed).isTrue();
    }

    @Test
    void waitsForAsynchronousScopeCleanupBeforeCompleting() {
        TenantId tenant = TenantId.generate();
        AtomicBoolean closeStarted = new AtomicBoolean();
        CompletableFuture<Void> closeCompletion = new CompletableFuture<>();
        TenantExecutionContext context = new TenantExecutionContext() {
            @Override public TenantId tenantId() { return tenant; }
            @Override public Instant expiresAt() { return NOW.plusSeconds(30); }
            @Override public CompletableFuture<Void> close() {
                closeStarted.set(true);
                return closeCompletion;
            }
        };
        TenantWorkExecutionService service = new TenantWorkExecutionService(
                candidate -> CompletableFuture.completedFuture(context),
                (candidate, scope) -> CompletableFuture.completedFuture(null), CLOCK);

        var execution = service.execute(candidate(tenant)).toCompletableFuture();
        assertThat(closeStarted).isTrue();
        assertThat(execution.isDone()).isFalse();

        closeCompletion.complete(null);
        execution.join();
        assertThat(execution.isDone()).isTrue();
    }

    private static TenantWorkCandidate candidate(TenantId tenant) {
        return candidate(tenant, NOW.minusSeconds(1), NOW.plusSeconds(60));
    }
    private static TenantWorkCandidate candidate(TenantId tenant, Instant dueAt, Instant expiresAt) {
        return new TenantWorkCandidate(tenant, "artifact-reconciliation", "run-123",
                dueAt, expiresAt, "revision-7");
    }
    private static TenantExecutionContext context(TenantId tenant, Instant expiresAt, AtomicBoolean closed) {
        return new TenantExecutionContext() {
            @Override public TenantId tenantId() { return tenant; }
            @Override public Instant expiresAt() { return expiresAt; }
            @Override public CompletableFuture<Void> close() { closed.set(true); return CompletableFuture.completedFuture(null); }
        };
    }
}
