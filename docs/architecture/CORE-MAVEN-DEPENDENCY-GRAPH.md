# Maven Reactor and BOM Topology — M0-D

- **Status:** Static POM/tree inspection, parent-coordinate repairs and BOM inventory; Maven effective-POM graph and builds not yet run
- **Baseline inspected:** `andalus-ai/numu` default branch `main`, 2026-11-30; implementation changes recorded on `chore/core-consolidation-m0d-bom-audit`
- **Tool evidence:** Git tree contains 2,445 entries and 77 files named `pom.xml`
- **Related tooling:** `scripts/architecture/audit_maven_reactors.py`

## 1. Executive findings

The live repository tree differs materially from the source-root inventory inherited from the 2026-11-12 capability matrix snapshot.

| Finding | Evidence | Impact |
|---|---|---|
| No repository-root `pom.xml` | The complete recursive Git tree has no root-level POM | Do not use `mvn` from repository root as the canonical build |
| 77 POM files exist | Recursive tree scan | Inventory must be based on actual paths, not previous source-root counts |
| Two apparent top-level aggregator roots | `core/pom.xml` and `common/pom.xml` both declare modules and are not declared as child modules by another POM in the inspected tree | Validate them independently before assuming a single reactor |
| Core is the main platform aggregator | `core/pom.xml` declares parent, BOM, Foundation, event, integration, runtime, workflow, scope, planning and aggregate modules | Keep Core build and platform ownership centered on this reactor |
| Common parent path | `common/pom.xml` inherits `numou-parent` from `../core/parent/pom.xml` | The aggregator resolves against the shared parent; Maven validation remains pending |
| Tenancy's current source path is under Common | The tree contains `common/tenancy/**`, not a top-level `tenancy/**` directory | The earlier inventory's `tenancy/` canonical path is not supported by this snapshot |
| Core reactor boundary | `core/pom.xml` declares in-repository modules and includes `../common/tenancy` | Extracted repositories are not aggregated as sibling checkouts; Tenancy is included from its current in-repository path |
| Capability source roots from the old inventory are absent | Top-level directories are only `.github`, `common`, `core`, `docs`, `scripts`, `tests`, and `tools` | Treat prior extraction mappings as intended ownership, not evidence of current source presence |

## 2. Candidate reactor entry points

### `core/pom.xml`

Coordinates: `tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT`

Parent: `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT`, relative path `parent/pom.xml`.

Declared in-repository modules:

- `parent`, `bom`
- `foundation`, `ecosystem`, `event`, `integration`, `observability`, `reliability`, `cache`, `plugin`
- `runtime`, `runtime-quarkus`, `workflow`, `scope`, `planning`, `aggregate`

Declared module paths that escape the repository root:

- `../../tenancy`
- `../../identity`
- `../../documents`
- `../../advertising`
- `../../attendee`
- `../../feedback`
- `../../survey`
- `../../developer-platform`

The latter group must not be silently normalized to a different path. Confirm whether these modules were meant to be separate repositories, previously nested directories, or removed from this reactor. Until then, they are unresolved reactor declarations.

### `common/pom.xml`

Coordinates: `tech.kayys.numou:numou-common:0.1.0-SNAPSHOT` (group/version inherited).

Parent declaration: `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT` with `../core/parent/pom.xml`.

Declared children: `analytics` and `numou-communication`.

The declared relative path targets the shared parent POM in Core. Maven model validation is still required to confirm the reactor and inherited model.

### Nested aggregators

The tree also contains module-level aggregators for Foundation, event, integration, ecosystem, reliability, cache, observability, planning, scope, aggregate, tenancy, quantity, scheduling, analytics, and application-platform. These are nested POMs and should not be counted as independent top-level reactors without checking their parent/module inclusion.

## 3. POM path inventory

The 77 POMs in the inspected default-branch tree are grouped below. This is a path inventory, not a statement that every module is buildable.

| Area | POM count | Observed paths |
|---|---:|---|
| Core parent / BOM / root | 3 | `core/pom.xml`, `core/parent/pom.xml`, `core/bom/pom.xml` |
| Core Foundation | 6 | `core/foundation/pom.xml` and five Foundation child POMs |
| Core ecosystem | 4 | `core/ecosystem/pom.xml` and three child POMs |
| Core event | 7 | `core/event/pom.xml` and six child POMs |
| Core integration | 4 | `core/integration/pom.xml` and three child POMs |
| Core observability | 4 | `core/observability/pom.xml` and three child POMs |
| Core reliability | 5 | `core/reliability/pom.xml` and five child POMs |
| Core cache | 3 | `core/cache/pom.xml` and two child POMs |
| Core planning | 4 | `core/planning/pom.xml` and three child POMs |
| Core scope | 5 | `core/scope/pom.xml` and five child POMs |
| Core aggregate | 3 | `core/aggregate/pom.xml` and two child POMs |
| Core runtime / plugin / workflow | 4 | `core/runtime/pom.xml`, `core/runtime-quarkus/pom.xml`, `core/plugin/pom.xml`, `core/workflow/pom.xml` |
| Common root / BOM / communication | 3 | `common/pom.xml`, `common/bom/pom.xml`, `common/numou-communication/pom.xml` |
| Common analytics | 2 | `common/analytics/pom.xml`, `common/analytics/domain/pom.xml` |
| Common application-platform | 4 | Root aggregator and three child POMs |
| Common quantity | 3 | Root aggregator, BOM and domain POM |
| Common scheduling | 6 | Root aggregator, BOM and four child POMs |
| Common tenancy | 6 | Root aggregator, BOM and four child POMs |
| Agent integration | 1 | `common/agent-integration/numou-agent-integration-application/pom.xml` |

**Counting note:** the grouped counts above sum to the recursive Git tree total of 77 POM files. Counts include each aggregator POM and each child POM exactly once.

### Remaining POM defect found during the parallel pass

- `common/tenancy/bom/pom.xml` declares parent coordinates `tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT`, while its `../pom.xml` relative path resolves to `common/tenancy/pom.xml`, whose artifactId is `numou-tenancy`.
- That BOM POM is not listed in the Tenancy aggregator's `<modules>`, and its artifactId `numou-bom` duplicates the Core platform BOM artifactId.
- This appears to be an orphaned/stale Tenancy BOM, but it is not deleted or renamed in this pass. Confirm whether it should be removed as obsolete or retained as a distinct, explicitly named Tenancy BOM before changing its publication contract.

## 4. Dependency-graph status

No resolved module-to-module dependency graph is published by this milestone. The POMs contain both actual dependencies and dependency-management entries; those must not be conflated. A complete graph requires Maven model building with profiles and properties resolved, followed by classification of compile, runtime, optional, test, imported-BOM and plugin relationships.

The Core BOM contains managed coordinates for technical platform modules and numerous business capabilities. A managed artifact entry is not a runtime dependency or proof of Core ownership. The static auditor now lists managed coordinates and whether a matching G:A is declared in any local POM; entries absent locally are informational because extracted repositories may publish them independently. It also reports duplicate BOM coordinates. Publication and consumer evidence are still required before pruning or renaming entries.

## 5. Required next actions

1. Run the new static auditor from a full checkout and commit its generated output only after verifying it matches the current branch.
2. Repair or explicitly retire invalid module paths in `core/pom.xml`; do not re-add extracted capability source directories merely to satisfy the reactor.
3. Decide whether `common` remains a separately buildable reactor or becomes a Core child; align its parent path and published parent coordinate accordingly.
4. Decide canonical placement of Tenancy: current tree says `common/tenancy`, while the prior ownership decision says Core Tenancy. Reconcile architecture docs and POMs before moving source.
5. Audit the Core BOM for managed entries belonging to extracted capabilities; retain only artifacts that Core is intentionally allowed to compose and that have a published coordinate.
6. Generate effective POMs and the actual dependency graph in CI with a clean local Maven repository.
7. Run independent Core and Common validation/builds after the topology has been corrected.

## 6. Safety / scope

M0-D repairs two BOM parent declarations and extends the static auditor to inventory BOM-managed coordinates, compare them with local POM declarations, and identify duplicate BOM GAVs. It deliberately leaves artifact coordinates and managed capability entries unchanged. Maven validation, effective-POM generation, publication checks, builds and tests remain pending.
