package tech.kayys.numou.planning.application.port.out;

import java.util.List;
import java.util.UUID;
import tech.kayys.numou.planning.domain.BudgetedCostEvidence;

/**
 * Reads approved baseline budget evidence for the requested tenant-scoped WBS nodes.
 * Implementations must enforce tenant, structure, baseline, approval and node filters
 * in their authoritative query; callers still validate returned evidence defensively.
 */
@FunctionalInterface
public interface BudgetedCostEvidenceSource {
    List<BudgetedCostEvidence> findApproved(
            UUID tenantId, UUID structureId, UUID baselineId, List<UUID> nodeIds);
}
