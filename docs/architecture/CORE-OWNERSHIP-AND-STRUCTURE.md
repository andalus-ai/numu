# Core Ownership and Repository Structure

- **Status:** Active cleanup contract; implementation is incremental.
- **Scope:** `andalus-ai/numu` repository structure, Maven reactor ownership and module classification.
- **Source baseline:** Current `main` tree reviewed for the Core/Common structure.

## 1. Repository purpose

`andalus-ai/numu` is the Numou Core repository. It is not a staging area for every capability repository and it is not a generic archive for abandoned code.

Core owns:
- the shared Maven parent and platform BOM;
- Foundation and canonical Tenancy;
- generic platform infrastructure and runtime composition;
- a deliberately small set of platform capabilities required to compose applications.

Business capabilities with independent domain ownership belong in their canonical capability repositories. A module does not belong in Core merely because multiple products can reuse it.

## 2. Structural rules

1. Every source module has one canonical owner and one documented classification.
2. Every Maven reactor has an intentional build entry point and documented module set.
3. A directory is not an owner by itself. Membership in a Maven reactor and ownership in the capability matrix must agree.
4. Do not keep orphan aggregators, stale POMs, abandoned scaffolding or obsolete architecture descriptions for historical convenience.
5. Do not delete a module solely because it is not currently included in an aggregator. First inspect its source, consumers, tests, migrations, workflows and publication history.
6. Do not move a module until its Maven parent paths, reactor inclusion, CI, publication and downstream consumers have a migration plan.
7. Capability implementations are optional dependencies. Core must not pull all business capabilities into every application.
8. Keep history in Git when deleting obsolete files; do not preserve dead source trees in the active repository as a substitute for version history.

## 3. Current module classification

The following is the intended classification of the current tree. It is a cleanup target, not a claim that every module has already been relocated or independently verified.

| Current path | Intended owner/class | Action |
|---|---|---|
| `core/parent`, `core/bom` | Core build and composition metadata | Keep |
| `core/foundation` | Core foundation primitives | Keep; keep narrow |
| `core/tenancy` | Core platform capability | Canonical Core reactor module |
| `core/event`, `integration`, `observability`, `reliability`, `cache` | Core infrastructure | Keep; verify each public API and adapter boundary |
| `core/runtime`, `runtime-quarkus`, `plugin` | Core runtime and extensibility | Keep; clarify composition responsibilities |
| `core/aggregate` | Shared persistence/aggregate infrastructure | Keep provisionally; verify overlap with Foundation and event persistence |
| `core/workflow` | Platform orchestration capability | Keep generic engine only; business workflow definitions remain capability-owned |
| `core/planning` | Neutral planning capability | Keep provisionally; project-specific behavior belongs to Project |
| `core/ecosystem` | Ecosystem capability | Keep provisionally; verify overlap with Identity, Commerce and marketplace ownership |
| `core/scope` | Platform execution/scope contracts | Keep provisionally; clarify boundary with Tenancy and Security |
| `common/quantity` | Shared measurement/quantity vocabulary | Consolidate under Foundation only after checking API and consumer usage |
| `common/scheduling` | Reusable Scheduling capability | Evaluate for independent `numou-scheduling` repository; do not classify as generic common code |
| `common/analytics` | Analytics capability | Move to a dedicated capability repository or remove only after source/consumer audit |
| `common/numou-communication` | Communication/notification domain | Reconcile with the existing Notification capability; avoid competing owners |
| `core/application-platform` | Optional application installation/control plane | Canonical independent Core platform-capability reactor; keep outside the base Core reactor |
| `common/agent-integration` | Optional agent/tool integration | Move under Core platform capabilities initially; keep optional and isolated |
| `developer-platform` | Developer Platform capability | Reconcile with its canonical repository and migration status before retaining or removing source copies |

## 4. Common directory policy

The current `common` directory contains Quantity, Scheduling, Analytics, Communication and Agent Integration. Tenancy has been relocated to `core/tenancy`, and Application Platform has been relocated to `core/application-platform`. These modules do not share one ownership or release lifecycle.

The target is to retire `common` as a catch-all source root.

- Move Core-owned modules into explicit Core categories.
- Consolidate genuinely primitive types into Foundation.
- Extract independent capabilities into their own repositories when their contracts and release lifecycle justify it.
- Remove duplicate or superseded source copies only after migration acceptance is evidenced.
- Keep no empty placeholder directory or aggregator solely to preserve the old layout.

## 5. Removal policy

A file or module is eligible for deletion when evidence shows it is obsolete, duplicated, unreferenced, superseded, or deliberately abandoned. Check at minimum:
- all Maven module declarations and parent `relativePath` values;
- source imports and cross-module dependencies;
- GitHub Actions workflows and scripts;
- architecture tests and build entry points;
- release/publication workflows and downstream consumers;
- migrations, schemas, resources and documentation references.

If a check cannot be completed, mark the item unresolved and do not represent it as safe to delete.

## 6. Cleanup sequence

1. Remove clearly obsolete legacy metadata and replace misleading repository documentation.
2. Produce a complete module/source inventory and map each module to its reactor, BOM, CI workflow and canonical repository.
3. Reconcile the Common modules and relocate Core-owned source modules.
4. Extract independent capability source only after consumer and release readiness checks.
5. Remove duplicate/staged/abandoned source copies after migration acceptance.
6. Enforce ownership and dependency boundaries in CI.

## 7. Current cleanup notes

- The obsolete `core/--pom.xml` legacy aggregator has been removed. It described an older `Framework` layout, Java 17 and Quarkus 3.6, and was not part of the active Core reactor.
- `core/README.md` has been replaced because it described an obsolete `Domain/` layout and old module portfolio.
- The repository has no root Maven POM; Core and Common remain distinct reactor entry points until their ownership and build topology are deliberately consolidated.
- Canonical Tenancy now lives at `core/tenancy`, is included by the Core reactor as `<module>tenancy</module>`, and inherits the shared parent through `../parent/pom.xml`.
- Application Platform now lives at `core/application-platform` as an independent optional reactor. It inherits `numou-parent` directly and is intentionally not aggregated by `core/pom.xml`, preventing optional installation/control-plane modules from becoming mandatory Core build dependencies.
- The 77-file Tenancy source tree was relocated without changing Java packages or Maven artifact IDs. No Tenancy implementation or business behavior was deleted.


## 8. Event foundation and deployment topology

Core Event owns the transport-neutral business-event envelope, event identity and
metadata contracts, publisher/subscriber ports, and reusable delivery adapters.
Standalone and modular-monolith applications use the in-memory adapter as their
default local transport. The composition root must share one bus instance between
publishers and subscribers.

Microservices use the same event contracts and ports with an explicitly configured
distributed adapter such as Kafka. Distributed transport must fail closed when its
configuration is missing; it must not silently fall back to local delivery.
The in-memory adapter is process-local and non-durable, so it is not a replacement
for transactional outbox/inbox reliability where crash recovery or atomic side
effects are required.

Detailed composition and delivery semantics are maintained in
[Event adapter documentation](../../core/event/event-adapter/README.md).
