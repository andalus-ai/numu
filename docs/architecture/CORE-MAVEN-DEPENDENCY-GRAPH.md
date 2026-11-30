# Maven Reactor Topology — M0-B

- **Status:** Static POM/tree inspection; Maven effective-POM graph and builds not yet run
- **Repository snapshot:** `andalus-ai/numu`, default branch `main`, inspected 2026-11-30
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
| Common has a stale parent path | `common/pom.xml` uses `../core/framework/pom.xml`; the inspected tree has `core/pom.xml` and `core/parent/pom.xml`, but no `core/framework/pom.xml` | Common's parent relationship requires repair or a documented compatibility bridge |
| Tenancy's current source path is under Common | The tree contains `common/tenancy/**`, not a top-level `tenancy/**` directory | The earlier inventory's `tenancy/` canonical path is not supported by this snapshot |
| Core declares modules outside the repository | `core/pom.xml` uses `../../tenancy`, `../../identity`, `../../documents`, `../../advertising`, `../../attendee`, `../../feedback`, `../../survey` and `../../developer-platform` | These module paths resolve outside the repository from the Core POM directory; Maven cannot treat them as in-repository modules |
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

Parent declaration: `tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT` with `../core/framework/pom.xml`.

Declared children: `analytics` and `numou-communication`.

The declared parent path does not exist in the inspected tree. The actual Core root is `core/pom.xml`; its shared parent is `core/parent/pom.xml`. This is a topology defect to resolve deliberately, not by changing paths blindly.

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
| Core reliability | 6 | `core/reliability/pom.xml` and five child POMs |
| Core cache | 3 | `core/cache/pom.xml` and two child POMs |
| Core planning | 4 | `core/planning/pom.xml` and three child POMs |
| Core scope | 6 | `core/scope/pom.xml` and five child POMs |
| Core aggregate | 3 | `core/aggregate/pom.xml` and two child POMs |
| Core runtime / plugin / workflow | 3 | `core/runtime/pom.xml`, `core/runtime-quarkus/pom.xml`, `core/plugin/pom.xml`, `core/workflow/pom.xml` |
| Common root / BOM / communication | 3 | `common/pom.xml`, `common/bom/pom.xml`, `common/numou-communication/pom.xml` |
| Common analytics | 2 | `common/analytics/pom.xml`, `common/analytics/domain/pom.xml` |
| Common application-platform | 4 | Root aggregator and three child POMs |
| Common quantity | 3 | Root aggregator, BOM and domain POM |
| Common scheduling | 5 | Root aggregator, BOM and four child POMs |
| Common tenancy | 6 | Root aggregator, BOM and four child POMs |
| Agent integration | 1 | `common/agent-integration/numou-agent-integration-application/pom.xml` |

**Counting note:** the grouped counts above are a navigation aid; the recursive Git tree's exact total of 77 is authoritative. The Core runtime/plugin/workflow group has four paths, not three.

## 4. Dependency-graph status

No resolved module-to-module dependency graph is published by this milestone. The POMs contain both actual dependencies and dependency-management entries; those must not be conflated. A complete graph requires Maven model building with profiles and properties resolved, followed by classification of compile, runtime, optional, test, imported-BOM and plugin relationships.

The Core BOM's dependency-management section contains artifact entries for capabilities such as Identity, Security, Workforce, Budget, Project, Construction, Asset, Attendee and Leaderboard. A managed artifact entry is not proof that the Core runtime depends on or owns that capability. The BOM should be reviewed separately for stale, unpublished, or extracted artifact coordinates.

## 5. Required next actions

1. Run the new static auditor from a full checkout and commit its generated output only after verifying it matches the current branch.
2. Repair or explicitly retire invalid module paths in `core/pom.xml`; do not re-add extracted capability source directories merely to satisfy the reactor.
3. Decide whether `common` remains a separately buildable reactor or becomes a Core child; align its parent path and published parent coordinate accordingly.
4. Decide canonical placement of Tenancy: current tree says `common/tenancy`, while the prior ownership decision says Core Tenancy. Reconcile architecture docs and POMs before moving source.
5. Audit the Core BOM for managed entries belonging to extracted capabilities; retain only artifacts that Core is intentionally allowed to compose and that have a published coordinate.
6. Generate effective POMs and the actual dependency graph in CI with a clean local Maven repository.
7. Run independent Core and Common validation/builds after the topology has been corrected.

## 6. Safety / scope

This milestone is inventory and build-topology evidence only. It does not delete, relocate, rename, or repackage any source module; it does not change public coordinates; and it does not claim that any Maven build or test has passed.
