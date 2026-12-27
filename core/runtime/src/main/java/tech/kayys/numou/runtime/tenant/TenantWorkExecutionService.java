package tech.kayys.numou.runtime.tenant;

import java.time.Clock;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

/**
 * Framework-neutral execution boundary for one tenant work candidate.
 * Does not discover tenants, schedule polling, or provide distributed admission.
 */
public final class TenantWorkExecutionService {
    private final TenantExecutionContextProvider contextProvider;
    private final TenantWorkHandler handler;
    private final Clock clock;

    public TenantWorkExecutionService(TenantExecutionContextProvider contextProvider, TenantWorkHandler handler) {
        this(contextProvider, handler, Clock.systemUTC());
    }

    public TenantWorkExecutionService(TenantExecutionContextProvider contextProvider,
                                      TenantWorkHandler handler, Clock clock) {
        this.contextProvider = Objects.requireNonNull(contextProvider, "Context provider is required");
        this.handler = Objects.requireNonNull(handler, "Work handler is required");
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }

    public CompletionStage<Void> execute(TenantWorkCandidate candidate) {
        Objects.requireNonNull(candidate, "Work candidate is required");
        var now = clock.instant();
        if (candidate.dueAt().isAfter(now)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Tenant work candidate is not due"));
        }
        if (!candidate.expiresAt().isAfter(now)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Tenant work candidate has expired"));
        }
        final CompletionStage<TenantExecutionContext> opening;
        try {
            opening = Objects.requireNonNull(contextProvider.open(candidate),
                    "Context provider returned a null completion stage");
        } catch (Throwable failure) {
            return CompletableFuture.failedFuture(failure);
        }
        return opening.thenCompose(context -> executeWithinScope(candidate, context));
    }

    private CompletionStage<Void> executeWithinScope(TenantWorkCandidate candidate, TenantExecutionContext context) {
        if (context == null) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Context provider returned no tenant execution context"));
        }
        Throwable validationFailure = null;
        try {
            if (context.tenantId() == null || !candidate.tenantId().equals(context.tenantId())) {
                throw new SecurityException("Tenant execution context does not match the work candidate");
            }
            if (!candidate.expiresAt().isAfter(clock.instant())) {
                throw new SecurityException("Tenant work candidate expired before its scope was opened");
            }
            if (context.expiresAt() == null || !context.expiresAt().isAfter(clock.instant())) {
                throw new SecurityException("Tenant execution context is expired");
            }
        } catch (Throwable failure) {
            validationFailure = failure;
        }
        if (validationFailure != null) return closeAndFail(context, validationFailure);

        final CompletionStage<Void> execution;
        try {
            execution = Objects.requireNonNull(handler.execute(candidate, context),
                    "Tenant work handler returned a null completion stage");
        } catch (Throwable failure) {
            return closeAndFail(context, failure);
        }
        return execution.handle((ignored, executionFailure) -> unwrap(executionFailure))
                .thenCompose(primary -> close(context).handle((ignored, closeFailure) -> {
                    Throwable cleanup = unwrap(closeFailure);
                    if (primary != null) {
                        if (cleanup != null) primary.addSuppressed(cleanup);
                        throw new CompletionException(primary);
                    }
                    if (cleanup != null) throw new CompletionException(cleanup);
                    return null;
                }));
    }

    private CompletionStage<Void> closeAndFail(TenantExecutionContext context, Throwable primary) {
        return close(context).handle((ignored, closeFailure) -> {
            Throwable cleanup = unwrap(closeFailure);
            if (cleanup != null) primary.addSuppressed(cleanup);
            throw new CompletionException(primary);
        });
    }

    private static CompletionStage<Void> close(TenantExecutionContext context) {
        try {
            return Objects.requireNonNull(context.close(), "Tenant execution context returned a null close stage");
        } catch (Throwable failure) {
            return CompletableFuture.failedFuture(failure);
        }
    }

    private static Throwable unwrap(Throwable failure) {
        if (failure instanceof CompletionException completion && completion.getCause() != null) {
            return completion.getCause();
        }
        return failure;
    }
}
