package tech.kayys.numou.planning.application.port.out;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tech.kayys.numou.planning.domain.CumulativeActualCostEvidence;

/**
 * Reads approved cumulative actual-cost evidence as of one report date for the
 * requested tenant-scoped WBS nodes. Implementations must enforce all scope filters.
 */
@FunctionalInterface
public interface CumulativeActualCostEvidenceSource {
    List<CumulativeActualCostEvidence> findApproved(
            UUID tenantId, UUID structureId, LocalDate asOfDate, List<UUID> nodeIds);
}
