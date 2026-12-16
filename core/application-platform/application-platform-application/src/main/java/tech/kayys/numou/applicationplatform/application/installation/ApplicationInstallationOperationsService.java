package tech.kayys.numou.applicationplatform.application.installation;

import tech.kayys.numou.applicationplatform.application.installation.ApplicationInstallationOperationsPort.*;
import tech.kayys.numou.applicationplatform.domain.installation.ApplicationInstallationId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionStage;

/**
 * Application-layer facade for operator actions. The host supplies authorization
 * from its authenticated principal; callers cannot grant themselves tenant scope.
 */
public final class ApplicationInstallationOperationsService {
    private final ApplicationInstallationOperationsPort operations;
    private final ApplicationInstallationOperatorAuthorizationPort authorization;

    public ApplicationInstallationOperationsService(ApplicationInstallationOperationsPort operations,
            ApplicationInstallationOperatorAuthorizationPort authorization) {
        this.operations = Objects.requireNonNull(operations, "operations");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
    }

    public CompletionStage<List<TransitionEntry>> history(TenantId tenantId, String actorId,
            ApplicationInstallationId installationId, int limit) {
        requireActor(actorId);
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("limit must be between 1 and 100");
        return authorization.assertCanInspect(tenantId, actorId)
                .thenCompose(ignored -> operations.history(tenantId, installationId, limit));
    }

    public CompletionStage<List<DeadLetterEntry>> deadLetters(TenantId tenantId, String actorId, int limit) {
        requireActor(actorId);
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("limit must be between 1 and 100");
        return authorization.assertCanInspect(tenantId, actorId)
                .thenCompose(ignored -> operations.deadLetters(tenantId, limit));
    }

    public CompletionStage<List<RedriveAuditEntry>> redriveHistory(TenantId tenantId, String actorId,
            ApplicationInstallationId installationId, int limit) {
        requireActor(actorId);
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("limit must be between 1 and 100");
        return authorization.assertCanInspect(tenantId, actorId)
                .thenCompose(ignored -> operations.redriveHistory(tenantId, installationId, limit));
    }

    public CompletionStage<OperationsPage<TransitionEntry>> historyPage(TenantId tenantId, String actorId,
            ApplicationInstallationId installationId, int limit, OperationsPageCursor cursor) {
        requireInspection(tenantId, actorId, installationId, limit);
        Objects.requireNonNull(installationId, "installationId");
        validateCursor(cursor, true);
        return authorization.assertCanInspect(tenantId, actorId)
                .thenCompose(ignored -> operations.historyPage(tenantId, installationId, limit, cursor));
    }

    public CompletionStage<OperationsPage<DeadLetterEntry>> deadLettersPage(TenantId tenantId, String actorId,
            int limit, OperationsPageCursor cursor) {
        requireInspection(tenantId, actorId, null, limit);
        validateCursor(cursor, false);
        return authorization.assertCanInspect(tenantId, actorId)
                .thenCompose(ignored -> operations.deadLettersPage(tenantId, limit, cursor));
    }

    public CompletionStage<OperationsPage<RedriveAuditEntry>> redriveHistoryPage(TenantId tenantId, String actorId,
            ApplicationInstallationId installationId, int limit, OperationsPageCursor cursor) {
        requireInspection(tenantId, actorId, installationId, limit);
        Objects.requireNonNull(installationId, "installationId");
        validateCursor(cursor, false);
        return authorization.assertCanInspect(tenantId, actorId)
                .thenCompose(ignored -> operations.redriveHistoryPage(tenantId, installationId, limit, cursor));
    }

    private static void requireInspection(TenantId tenantId, String actorId,
            ApplicationInstallationId installationId, int limit) {
        requireActor(actorId);
        Objects.requireNonNull(tenantId, "tenantId");
        if (installationId == null && limit < 1) throw new IllegalArgumentException("limit must be between 1 and 100");
        if (installationId == null && limit > 100 || installationId != null && (limit < 1 || limit > 100))
            throw new IllegalArgumentException("limit must be between 1 and 100");
    }

    private static void validateCursor(OperationsPageCursor cursor, boolean history) {
        if (cursor != null && cursor.isHistoryCursor() != history)
            throw new IllegalArgumentException(history
                    ? "transition history requires a revision cursor"
                    : "operational history requires a chronological cursor");
    }

    public CompletionStage<RedriveResult> redrive(RedriveCommand command) {
        Objects.requireNonNull(command, "command");
        return authorization.assertCanRedrive(command.tenantId(), command.actorId())
                .thenCompose(ignored -> operations.redrive(command));
    }

    private static void requireActor(String actorId) {
        if (actorId == null || actorId.isBlank() || actorId.length() > 200)
            throw new IllegalArgumentException("authenticated actor is required");
    }
}
