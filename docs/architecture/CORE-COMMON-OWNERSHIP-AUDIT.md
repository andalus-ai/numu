# Core/Common Ownership Audit — M2 and M3

- **Snapshot:** 2026-12-16
- **Repository:** `andalus-ai/numu`
- **Scope:** `common/`, `core/`, and `developer-platform/`
- **Status:** Live-tree audit; source deletion and cross-repository transfer are separate acceptance steps.

## Executive decision

`common/` is not a valid long-term architectural boundary. It mixes business capabilities, shared primitives, integration code, and historical copies. Core should own only reusable platform infrastructure and genuinely neutral primitives. Business capabilities must have one canonical capability owner and must not be re-aggregated merely because several products consume them.

Do not delete a source tree solely because a destination repository name exists. A transfer is complete only after source-to-target file/API/migration reconciliation, independent Maven build, tests, publication, and consumer migration are evidenced.

## M3 — Agent Integration disposition

### Evidence

- The source contains one application module with nine production Java classes and four unit-test classes, plus module documentation and a Maven POM.
- The implementation defines transport-neutral agent tool contracts and discovery use cases: verified caller context, tool metadata/provider ports, capability-aware catalog filtering, authorization-filtered discovery, tool description, and discoverable-capability listing.
- No in-repository consumers were found in the inspected repository search/tree. This does not prove that no external consumer exists.
- It is not part of `common/pom.xml` and is currently an orphaned Maven child.
- Its POM referenced the removed `core/framework/pom.xml` and obsolete `numou-framework` parent.
- `developer-platform/` is the logical owner, but its current workflow references a missing `developer-platform/pom.xml` and removed `core/framework` tree. Its visible catalog-adapter directory contains a milestone document rather than a Maven module.

### Decision

Preserve the source and tests. Do not delete it and do not move it into `core/integration`: agent tool discovery is developer-facing application functionality, not generic external-system integration infrastructure.

Until Developer Platform has a real, reconciled reactor, retain the module at its current source path as an explicitly temporary staging location. It is not a permanent Common capability.

### M3 changes

- Point the module to canonical `core/parent/pom.xml` using a valid relative path.
- Correct the README's stale source path and build instructions.
- Add Maven model validation and a dedicated unit-test workflow for this module.
- Keep all production and test source files intact.

### Acceptance still pending

- CI must prove that the module resolves the shared parent and all tests pass.
- Developer Platform must receive a working aggregator and reconcile its registry/catalog source before Agent Integration is physically moved there.
- Search external repositories/consumers and migrate public artifact coordinates before source relocation.

## Live common tree

| Path | Live build status | Ownership decision | Action |
|---|---|---|---|
| `common/agent-integration` | Not included by `common/pom.xml`; M3 repairs its leaf parent and adds explicit CI | Developer tooling / agent integration, not generic common | Preserve temporarily; relocate to Developer Platform only after its reactor and consumers are verified |
| `common/analytics` | Included by common reactor | Analytics is a business capability, not a technical common primitive | Keep source intact temporarily; inventory consumers and plan a separate Analytics capability boundary |
| `common/bom` | Included by common reactor | No independent ownership; only manages Analytics and Communication artifacts | Remove after those artifacts have authoritative BOM ownership and consumers are migrated |
| `common/numou-communication` | Included by common reactor | Communication capability | A repository named `numou-communication` exists, but destination tree/build acceptance was not verifiable; do not delete source yet |
| `common/quantity` | Not included by common reactor; has its own nested reactor and BOM | Neutral measurement/quantity capability | A repository named `numou-quantity` exists, but destination tree/build acceptance was not verifiable; do not delete source yet |
| `common/scheduling` | Not included by common reactor; has its own nested reactor and BOM | Independent, resource-agnostic Scheduling capability | Preserve in current source; Workforce is a consumer/constraint provider, not the owner. No dedicated destination repository was found; see M6 reconciliation |

## Important build facts

- `common/pom.xml` aggregates only `bom`, `analytics`, and `numou-communication`.
- `agent-integration`, `quantity`, and `scheduling` are not children of the Common reactor.
- Agent Integration now resolves `core/parent/pom.xml`; dedicated CI validates its Maven model and executes unit tests.
- `common/bom` manages only Analytics and Communication artifacts.
- `core/pom.xml` is the platform reactor and deliberately excludes extracted business capabilities.
- `developer-platform/` has no Maven aggregator POM. Its workflow still references a missing aggregator and the removed `core/framework` tree; repair it as a separate Developer Platform milestone.

## Target structure

```text
numu (Core Platform repository)
├── core/
│   ├── parent/                 # published shared Maven parent
│   ├── bom/                    # Core platform BOM only
│   ├── foundation/             # neutral primitives and kernel
│   ├── tenancy/                # canonical tenant lifecycle/context
│   ├── event/                  # platform event infrastructure
│   ├── integration/            # provider-neutral integration infrastructure
│   ├── observability/
│   ├── reliability/
│   ├── cache/
│   ├── plugin/
│   ├── runtime/
│   ├── runtime-quarkus/
│   ├── workflow/
│   └── application-platform/   # optional composition/installation platform
├── developer-platform/         # developer-facing capabilities and a valid reactor
└── docs/                       # architecture, ownership and extraction evidence

Separate capability repositories own Analytics, Communication, Quantity and Workforce/Scheduling.
```

The target is logical ownership, not a mandate to create a Maven module for every directory. A repository can contain several cohesive capabilities when ownership and release lifecycle justify it.

## Cleanup sequence

1. **M2 — Ownership audit:** record the live tree, reactor membership, broken parent reference, destination evidence gaps and target boundaries.
2. **M3 — Agent Integration disposition:** preserve and repair the orphaned child build; stage it for later Developer Platform relocation.
3. **M4 — Developer Platform reactor reconciliation:** repair the stale workflow, establish the actual aggregator and reconcile API Catalog/Agent Integration ownership and dependencies.
4. **M5 — Quantity and Communication reconciliation:** compare source files, public artifacts, BOM entries, migrations and consumers against destinations. Delete source copies only after destination build and consumer migration are verified.
5. **M6 — Scheduling ownership reconciliation:** correct the old Workforce ownership assumption. Keep Scheduling as an independent resource-agnostic capability; do not move it into Workforce. Establish a dedicated destination, durable persistence, independent CI/publication and consumer migration before removing the Common source.
6. **M7 — Analytics extraction:** decide the canonical Analytics repository and contract; remove Analytics from Common only after its destination and consumers are accepted.
7. **M8 — Remove Common reactor:** when no owned modules remain, delete `common/pom.xml`, `common/bom`, and empty scaffolding.

## Acceptance gates for destructive cleanup

- No source or test files silently lost; compare manifests and Git history.
- No consumer imports stale artifact coordinates or relative paths.
- Each destination builds from a clean checkout without locally installed snapshots.
- Capability BOMs manage only their own artifacts and declared prerequisites.
- Workflows and architecture checks no longer reference removed paths.
- Update the module inventory, capability matrix and dependency graph from live POMs after each transfer.
- No source directory is called migrated or verified without independent CI evidence.

## Explicit non-goals

- Do not move business capabilities into Core/Foundation merely to simplify Maven builds.
- Do not retain an empty Common aggregator as a miscellaneous parking lot.
- Do not duplicate Quantity, Scheduling, Communication or Analytics implementations across repositories.
- Do not remove a source tree based only on a repository name, README statement or local backup; the backup is a recovery option, not migration evidence.



## M5 — Quantity and Communication destination reconciliation (2026-12-17)

Both destination repositories now have a definitive negative acceptance result: `andalus-ai/numou-quantity` and `andalus-ai/numou-communication` are empty Git repositories (GitHub reports size 0; recursive tree lookup returns HTTP 409). Neither contains a commit, Maven reactor, source, tests, CI, release or published artifact. A repository name is not transfer evidence.

**Decision:** preserve both Common source trees. Quantity has 4 production Java classes, 2 unit-test classes and its own nested reactor/BOM; it remains outside `common/pom.xml`. Communication has 10 production Java classes and no visible module tests; it is currently included in the Common reactor and managed by `common/bom`. Do not remove Communication's reactor or BOM entry until a destination artifact and consumers are verified. Exact manifests, GAVs, dependency observations and acceptance gates are in [M5 transfer status](COMMON-CAPABILITY-TRANSFER-STATUS-M5.md).

GitHub code search found no exact artifact-coordinate matches in the accessible organization, but this is not a complete consumer inventory. No migration is claimed and no source deletion is included.

## M4 — Developer Platform reactor reconciliation (2026-12-16)

The live `developer-platform/` tree contains only `developer-api-catalog-postgres-adapter/ARTIFACT-RECONCILIATION-M5L.md`. It has no local Java module and no `developer-platform/pom.xml` aggregator. The M5l file is a proposed capability milestone specification, not a buildable adapter implementation.

The former `.github/workflows/developer-platform.yml` attempted to install `core/framework` POMs that no longer exist, build Cache/Identity/Document Storage modules from paths not present in this repository, and verify the absent Developer Platform aggregator. It therefore provided no valid local build evidence and coupled Core CI to other repositories' source layouts.

**Decision:** remove the stale workflow and do not create an empty aggregator. Developer Platform CI will be introduced alongside its first real local module. Cache, Identity, Document Storage and other external capabilities must be built/tested in their owning repositories and consumed through versioned contracts.

Ownership boundaries and the M5l read-only reconciliation constraints are recorded in [Developer Platform Ownership and Build Boundary](DEVELOPER-PLATFORM-OWNERSHIP.md). Agent Integration remains temporarily staged under `common/agent-integration`; physical relocation waits until this repository has a real owning module, GAV/dependency plan, source/test parity and clean independent build.


## M7 — Analytics ownership and extraction reconciliation (2026-12-20)

The live `common/analytics` tree contains one nested Maven reactor (`numou-analytics`) with a single `domain` module. The domain module declares GAV `tech.kayys.numou:numou-analytics-domain:0.1.0-SNAPSHOT`, inherits from `numou-analytics`, and depends on `numou-foundation`. The parent aggregator inherits from `numou-common`; `common/pom.xml` includes Analytics, and `common/bom` manages `numou-analytics-domain`.

The recursive tree shows nine production Java source files across identifiers, Dashboard/KPI/ReportDefinition models and value objects; no test source files, application/service, SPI, adapter, persistence/migration, API contract or Analytics-specific workflow were found. Dashboard currently stores chart/query/data-source configuration, while KPI and report classes are definitions rather than a demonstrated metric execution or reporting engine. These are source-tree observations, not proof that no external implementation or consumer exists.

Organization repository searches for `numou-analytics` and `numou analytics`, plus scoped code searches for the Analytics GAV/package, returned no destination or consumer matches. Search coverage is incomplete and absence is not proof of no consumers. No destination repository, published artifact, independent CI/build or consumer migration was accepted.

**Decision:** Analytics is a business capability, not a neutral Common primitive. Keep the source, its current reactor inclusion and Common BOM entry unchanged for now. Do not create a placeholder destination or delete/relocate source. Establish a canonical Analytics repository only with a concrete module plan, source/test parity, stable public contracts, independent clean build/CI, publication and verified consumer migration. Separate dashboard/KPI/report definition ownership from query execution, semantic metric computation, data ingestion/warehouse concerns and visualization adapters; those responsibilities need explicit contracts and must not be silently bundled into this small domain module. See [Analytics Ownership Reconciliation — M7](ANALYTICS-OWNERSHIP-RECONCILIATION-M7.md).


## M8 — Common reactor removal readiness (2026-12-20)

**Decision: Common is not removable.** The live `common/pom.xml` still aggregates `bom`, `analytics` and `numou-communication`. The Common BOM still manages `numou-analytics-domain` and `numou-communication-domain`. Neither capability has an accepted destination or verified consumer migration.

Communication source inventory:
- `common/numou-communication` is one Maven artifact, `tech.kayys.numou:numou-communication-domain:0.1.0-SNAPSHOT`, inheriting from `numou-common` and depending on `numou-foundation`.
- The source tree has 22 entries and ten production Java files: Message, Notification, Template, three identifiers and four value objects.
- No test source files, application/SPI/adapter/persistence modules or Communication-specific CI workflow are visible.
- The destination repository `andalus-ai/numou-communication` exists but its live GitHub repository metadata reports size 0; it has no source tree, POM, tests, CI or release evidence.
- Scoped organization code search found no matching artifact/package consumer references. Search/index coverage is incomplete and this is not proof that no consumers exist.

The Communication domain owns message, notification and template concepts, but the current source is only a domain model, not a complete delivery platform. Delivery providers, channel adapters, retries, delivery receipts, template rendering, consent/preferences, tenant isolation, audit and outbox/idempotency behavior require explicit capability/application contracts and tests before extraction.

Analytics remains in Common per M7. Therefore neither removing the Communication module nor deleting the Common BOM/aggregator is safe. The prior roadmap's "M8 — Remove Common reactor" is superseded by this readiness assessment: M8 records blockers and does not perform destructive cleanup. See [Common Reactor Removal Readiness — M8](COMMON-REACTOR-REMOVAL-READINESS-M8.md).
