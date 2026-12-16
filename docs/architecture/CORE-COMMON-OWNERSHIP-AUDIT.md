# Core/Common Ownership Audit — M2

- **Snapshot:** 2026-12-16
- **Repository:** `andalus-ai/numu`
- **Scope:** `common/`, `core/`, and `developer-platform/`
- **Status:** Live-tree audit; source deletion and cross-repository transfer are separate acceptance steps.

## Executive decision

`common/` is not a valid long-term architectural boundary. It mixes business capabilities, shared primitives, integration code, and historical copies. Core should own only reusable platform infrastructure and genuinely neutral primitives. Business capabilities must have one canonical capability owner and must not be re-aggregated merely because several products consume them.

Do not delete a source tree solely because a destination repository name exists. A transfer is complete only after source-to-target file/API/migration reconciliation, independent Maven build, tests, publication, and consumer migration are evidenced.

## Live common tree

| Path | Live build status | Ownership decision | Action |
|---|---|---|---|
| `common/agent-integration` | Not included by `common/pom.xml`; leaf POM references missing `core/framework/pom.xml` and parent artifact `numou-framework` | Developer tooling / agent integration, not generic common | Quarantine from the common reactor; inspect consumers and choose Core Integration or a Developer Platform owner before relocation/removal |
| `common/analytics` | Included by common reactor | Analytics is a business capability, not a technical common primitive | Keep source intact temporarily; inventory consumers and plan a separate Analytics capability boundary |
| `common/bom` | Included by common reactor | No independent ownership; only manages Analytics and Communication artifacts | Remove after those artifacts have authoritative BOM ownership and consumers are migrated |
| `common/numou-communication` | Included by common reactor | Communication capability | A repository named `numou-communication` exists, but destination tree/build acceptance was not verifiable in this audit; do not delete source yet |
| `common/quantity` | Not included by common reactor; has its own nested reactor and BOM | Neutral measurement/quantity capability, consumed by multiple business capabilities | A repository named `numou-quantity` exists, but destination tree/build acceptance was not verifiable; do not delete source yet |
| `common/scheduling` | Not included by common reactor; has its own nested reactor and BOM | Workforce-owned scheduling capability; resource-agnostic scheduling contracts may be consumed by other capabilities | Transfer/reconcile with `numou-workforce`; the current Workforce tree does not yet show a scheduling module, so this is not a completed extraction |

## Important build facts

- `common/pom.xml` aggregates only `bom`, `analytics`, and `numou-communication`.
- `agent-integration`, `quantity`, and `scheduling` are present in the source tree but are not children of the Common reactor.
- The agent-integration leaf POM has a stale parent reference to `../../core/framework/pom.xml`; that path does not exist in the live Core tree.
- `common/bom` manages only `numou-analytics-domain` and `numou-communication-domain`.
- `core/pom.xml` is the platform reactor and deliberately excludes extracted business capabilities. Do not add all business capabilities to Core to make the build convenient.
- `developer-platform/` currently has no Maven aggregator POM. Its visible API-catalog adapter directory is not enough evidence to establish a complete Developer Platform reactor.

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
├── developer-platform/         # only developer-facing platform capabilities, with its own reactor if needed
└── docs/                       # architecture, ownership and extraction evidence

Separate capability repositories own Analytics, Communication, Quantity and Workforce/Scheduling.
```

The target is logical ownership, not a mandate to create a Maven module for every directory. A repository can contain several cohesive capabilities when their ownership and release lifecycle justify it.

## Cleanup sequence

1. **M2 — Ownership audit (this change):** record the live tree, reactor membership, broken parent reference, destination evidence gaps and target boundaries.
2. **M3 — Agent integration disposition:** search all source/docs/CI consumers; either relocate it to the correct platform owner with a valid parent/reactor, or remove it as abandoned. Do not leave a broken orphan POM.
3. **M4 — Quantity and Communication reconciliation:** compare every source file, public artifact, BOM entry, migration and consumer against the destination repositories. Delete source copies only after destination build and consumers are verified.
4. **M5 — Scheduling transfer:** move scheduling ownership into Workforce (or another explicitly approved owner), establish a clean independent build and migrate consumers before removing the Common copy.
5. **M6 — Analytics extraction:** decide the canonical Analytics repository and contract; remove Analytics from Common only after its destination and consumers are accepted.
6. **M7 — Remove Common reactor:** when no owned modules remain, delete `common/pom.xml`, `common/bom`, and empty directory scaffolding. Do not preserve a permanent catch-all Common module.

## Acceptance gates for destructive cleanup

- No source or test files silently lost; compare manifests and relevant Git history.
- No consumer imports stale artifact coordinates or relative paths into the old tree.
- Each destination builds from a clean checkout without locally installed snapshots.
- Capability BOMs manage only their own artifacts and declared prerequisites.
- Root/Core workflows and architecture checks no longer reference removed paths.
- Update `CORE-MODULE-INVENTORY.md`, the capability matrix, and dependency graph from live POMs after each transfer.
- No source directory is called migrated or verified without independent CI evidence.

## Explicit non-goals

- Do not move business capabilities into Core/Foundation merely to simplify Maven builds.
- Do not retain an empty `common` aggregator as a miscellaneous parking lot.
- Do not duplicate Quantity, Scheduling, Communication or Analytics implementations across repositories.
- Do not remove a source tree based only on a repository name, README statement, or local backup; the backup is a recovery option, not migration evidence.
