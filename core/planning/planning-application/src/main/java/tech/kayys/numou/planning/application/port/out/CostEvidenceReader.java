package tech.kayys.numou.planning.application.port.out;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tech.kayys.numou.planning.domain.BudgetedCostEvidence;
import tech.kayys.numou.planning.domain.CumulativeActualCostEvidence;

/**
 * Framework-neutral read contract for a host's approved project-cost evidence.
 *
 * <p>The host composes this port with its finance, ERP, BoQ or other authoritative
 * source. Planning deliberately does not depend on those capabilities' persistence
 * models or APIs.</p>
 */
public interface CostEvidenceReader {
    List<BudgetedCostEvidence> findApprovedBudgets(
            UUID tenantId, UUID structureId, UUID baselineId, List<UUID> nodeIds);

    List<CumulativeActualCostEvidence> findApprovedActualCosts(
            UUID tenantId, UUID structureId, LocalDate asOfDate, List<UUID> nodeIds);
}
