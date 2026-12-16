# Maven Reactor and BOM Topology — M0-E

- **Status:** Static POM/tree inspection, parent-coordinate repairs, distinct capability BOMs and ownership tests; Maven effective-POM graph and builds not yet run
- **Baseline inspected:** `andalus-ai/numu` default branch `main`, 2026-11-30; implementation changes recorded on `chore/core-consolidation-m0e-bom-ownership`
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
| Tenancy's canonical source path is under Core | The tree contains `core/tenancy/**` and the Core reactor declares `<module>tenancy</module>` | Common no longer owns Tenancy source |
| Core reactor boundary | `core/pom.xml` declares in-repository modules and includes `tenancy` | Extracted repositories are not aggregated as sibling checkouts; Tenancy is included from `core/tenancy/` |
| Capability source roots from the old inventory are absent | Top-level directories are only `.github`, `common`, `core`, `docs`, `scripts`, `tests`, and `tools` | Treat prior extraction mappings as intended ownership, not evidence of current source presence |

## 2. Candidate reactor entry points

### `core/pom.xml`

Coordinates: `tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT`

Parent: `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT`, relative path `parent/pom.xml`.

Declared in-repository modules include `parent`, `bom`, Foundation, ecosystem, event, integration, observability, reliability, cache, plugin, runtime, runtime-quarkus, workflow, scope, planning, aggregate, and the canonical Tenancy source at `tenancy`. The current POM does not declare sibling-repository paths outside this checkout.

### `common/pom.xml`

Coordinates: `tech.kayys.numou:numou-common:0.1.0-SNAPSHOT` (group/version inherited).

Parent declaration: `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT` with `../core/parent/pom.xml`.

Declared children: `bom`, `analytics` and `numou-communication`.

The Common BOM manages only `numou-analytics-domain` and `numou-communication-domain`.

The declared relative path targets the shared parent POM in Core. Maven model validation is still required to confirm the reactor and inherited model.

### Nested aggregators

The tree also contains module-level aggregators for Foundation, event, integration, ecosystem, reliability, cache, observability, planning, scope, aggregate, tenancy, quantity, scheduling, analytics, and the optional Core application-platform reactor. These are nested POMs and should not be counted as independent top-level reactors without checking their parent/module inclusion.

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
| Core application-platform | 4 | Independent optional root aggregator and three child POMs |
| Common quantity | 3 | Root aggregator, BOM and domain POM |
| Common scheduling | 6 | Root aggregator, BOM and four child POMs |
| Common tenancy | 6 | Root aggregator, BOM and four child POMs |
| Agent integration | 1 | `common/agent-integration/numou-agent-integration-application/pom.xml` |

**Counting note:** the grouped counts above sum to the recursive Git tree total of 77 POM files. Counts include each aggregator POM and each child POM exactly once.

### BOM ownership after M0-E

The repository now has five distinct BOM coordinates:

- Core: `tech.kayys.numou:numou-bom` — existing platform/composition catalog retained for compatibility.
- Common: `tech.kayys.numou:numou-common-bom` — Analytics and Communication artifacts only.
- Tenancy: `tech.kayys.numou:numou-tenancy-bom` — Tenancy artifacts only.
- Quantity: `tech.kayys.numou:numou-quantity-bom` — Quantity artifacts only.
- Scheduling: `tech.kayys.numou:numou-scheduling-bom` — Scheduling artifacts only.

The Common, Tenancy, Quantity and Scheduling BOMs are now declared as modules of their owning aggregators. Each capability BOM manages only its own artifacts; the Core catalog remains available separately. Quantity and Scheduling roots also inherit the actual shared `numou-parent` from `core/parent/pom.xml`. The Core BOM's existing managed catalog is deliberately retained; it is a version catalog, not a runtime dependency graph. See [Maven BOM Ownership](MAVEN-BOM-OWNERSHIP.md).

## 4. Dependency-graph status

No resolved module-to-module dependency graph is published by this milestone. The POMs contain both actual dependencies and dependency-management entries; those must not be conflated. A complete graph requires Maven model building with profiles and properties resolved, followed by classification of compile, runtime, optional, test, imported-BOM and plugin relationships.

The Core BOM contains managed coordinates for technical platform modules and numerous business capabilities. A managed artifact entry is not a runtime dependency or proof of Core ownership. The static auditor now lists managed coordinates and whether a matching G:A is declared in any local POM; entries absent locally are informational because extracted repositories may publish them independently. It also reports duplicate BOM coordinates. Publication and consumer evidence are still required before pruning or renaming entries.

## 5. Required next actions

1. Run the static POM audit and the new BOM ownership architecture tests in a full checkout.
2. Validate Core, Common, Tenancy, Quantity and Scheduling reactor models and effective POMs.
3. Verify each BOM can be published and independently imported by a consumer fixture.
4. Audit Core BOM managed capability entries against actual destination-repository publication and consumer evidence before pruning any compatibility entries.
5. Keep Tenancy's canonical source path documented as `core/tenancy/`; reconcile remaining capability source ownership separately.

## 6. Safety / scope

M0-E keeps the existing Core `numou-bom` coordinate, gives Common, Tenancy, Quantity and Scheduling distinct capability BOM coordinates, narrows each capability BOM to its own artifacts, and adds each BOM to its owning reactor. It also corrects Quantity and Scheduling parent paths and adds architecture tests. No capability source was moved or deleted as part of M0-E. Subsequent M1/M2 migrations are tracked separately. Maven validation, effective-POM generation, package/tests, publication and consumer checks remain pending.
