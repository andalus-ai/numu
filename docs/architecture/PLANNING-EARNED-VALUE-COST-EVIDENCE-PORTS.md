# Planning earned-value cost-evidence ports

## Problem

The earned-value application classes reference output contracts for approved budget and cumulative actual-cost evidence, but the referenced application output-port package was absent. This prevented the Core Maven reactor from compiling the Planning application module.

## Contract ownership

Planning owns the earned-value calculation and the scope/date/approval checks required to produce a report. It does not own accounting, payment, procurement, BoQ or ERP cost transactions.

The application module therefore defines three framework-neutral contracts:

- BudgetedCostEvidenceSource reads approved budget-at-completion evidence for one tenant, WBS structure, baseline and requested node set.
- CumulativeActualCostEvidenceSource reads approved cumulative actual cost for one tenant, WBS structure, report date and requested node set.
- CostEvidenceReader is the host composition seam used by CostEvidenceSourceAdapter and ValidatingCostEvidenceReader to expose and validate the two source contracts.

A host adapter may compose these ports with Finance, Budget, a BoQ provider or an external ERP. Planning must not depend on those capabilities' persistence models or private APIs.

## Security and data integrity

The authoritative provider must enforce tenant, structure, baseline/date, approval and requested-node filters in its query. ValidatingCostEvidenceReader provides defense in depth by rejecting evidence that escapes the requested scope, includes unapproved rows, or duplicates a node. This validation is not an authorization substitute.

## Verification

The application tests cover port delegation, immutable results, invalid requested scopes, cross-tenant evidence, unapproved evidence and unrequested WBS nodes. The Core Maven reactor and Quarkus 4 workflow remain the authoritative build verification.
