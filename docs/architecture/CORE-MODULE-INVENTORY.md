# Core Module Inventory — M0 (Live Tree Reconciliation)

- **Status:** Live path inventory reconciled; Core/Common reactor, parent and capability BOM ownership corrections implemented, Maven verification pending
- **Repository:** `andalus-ai/numu`
- **Branch:** `chore/core-consolidation-m0e-bom-ownership`
- **Snapshot date:** 2026-11-30
- **Evidence:** Recursive Git tree (2,445 entries, 77 POM files), `AGENTS.md`, and the POMs cited in `CORE-MAVEN-DEPENDENCY-GRAPH.md`

## 1. Important correction

The prior version of this document repeated source roots and POM counts from a 2026-11-12 capability-matrix snapshot. Those roots do not match the live tree inspected for M0-B. In particular, the current repository tree has no top-level `tenancy/`, `identity/`, `security/`, `finance/`, `commerce/`, `supply/`, `logistics/`, `mobility/`, or `workforce/` source roots.

Do not use the older counts as current filesystem evidence, and do not infer that every capability repository is fully migrated merely because its former source root is absent. Source presence, repository ownership, published artifacts, consumers, and migration acceptance are separate facts.

## 2. Live repository layout

The inspected tree has these top-level directories:

- `.github/`
- `common/`
- `core/`
- `docs/`
- `scripts/`
- `tests/`
- `tools/`

There is no repository-root `pom.xml`. The tree contains 77 POM files.

| Area | Observed source location | Current interpretation |
|---|---|---|
| Core platform | `core/` | Main platform Maven aggregator and technical platform modules |
| Shared/common | `common/` | Separate POM hierarchy; parent now targets `core/parent/pom.xml` through `numou-parent` |
| Tenancy | `core/tenancy/` | Canonical Core source path; explicitly aggregated by `core/pom.xml` |
| Identity | No matching top-level source root | Prior extraction mapping is not proof of destination repository acceptance |
| Security | No matching top-level source root | Prior staged-transfer status must be rechecked in `numou-security` |
| Finance | No matching top-level source root | Finance repository/build/consumer acceptance must be checked separately |
| Commerce | No matching top-level source root | Commerce repository/build/consumer acceptance must be checked separately |
| Customer | No matching top-level source root | Customer repository/build/consumer acceptance must be checked separately |
| Supply Chain | No matching top-level source root | Supply Chain repository/build/consumer acceptance must be checked separately |
| Logistics | No matching top-level source root | Logistics repository/build/consumer acceptance must be checked separately |
| Mobility | No matching top-level source root | Mobility repository/build/consumer acceptance must be checked separately |
| Workforce | No matching top-level source root | Workforce repository/build/consumer acceptance must be checked separately |

The exact Maven POM paths and declared reactor relationships are recorded in `CORE-MAVEN-DEPENDENCY-GRAPH.md`. The live POM scan is available through `scripts/architecture/audit_maven_reactors.py`.

## 3. Core boundary — target decision, not current path evidence

The intended Core responsibility remains:

- shared Maven parent and Core-owned BOM/version alignment;
- Foundation primitives and technical framework;
- tenant context, tenancy lifecycle and platform-level tenancy contracts, sourced at `core/tenancy/` and included by the Core reactor;
- eventing, integration, observability, reliability, cache, plugin, runtime and workflow infrastructure;
- application composition and platform extension points.

Core must not become a catch-all for extracted business capabilities. It must not regain private domain implementations from Identity, Security, Finance, Commerce, Customer, Supply Chain, Logistics, Mobility or Workforce merely to simplify a build.

The current Core BOM contains dependency-management entries for multiple capability artifacts. These entries must be reviewed individually: dependency management is not the same as a runtime dependency, but stale or unpublished coordinates still create maintenance and consumer risks.

## 4. Current Maven topology facts

- `core/pom.xml` is a candidate platform reactor root with parent `core/parent/pom.xml`.
- `common/pom.xml` is a separate candidate reactor root and declares `bom`, `analytics` and `numou-communication`.
- `core/application-platform/pom.xml` is an independent optional platform-capability reactor; it is not included in the base `core/pom.xml` reactor.
- `common/pom.xml` inherits `numou-parent` from `../core/parent/pom.xml`; Tenancy is included in Core from `core/tenancy/`.
- Quantity and Scheduling aggregators now inherit `numou-parent` from `../../core/parent/pom.xml`.
- Common, Tenancy, Quantity and Scheduling now each include a capability-scoped BOM module. Their unique BOM coordinates and managed artifact sets are documented in `MAVEN-BOM-OWNERSHIP.md`.
- The effective Maven dependency graph has not yet been generated; the current graph document distinguishes declared POM structure from resolved dependency edges.

See `CORE-MAVEN-DEPENDENCY-GRAPH.md` for details.

## 5. Capability migration status

Use these states, and attach repository-specific evidence before advancing any capability:

1. **Not inventoried** — source path, POMs, consumers and contracts not enumerated.
2. **Inventoried** — source modules, Maven coordinates, APIs, persistence and consumers recorded.
3. **Staged** — destination has a transfer, but independent acceptance gates are incomplete.
4. **Migrated** — destination is authoritative and consumers use destination contracts.
5. **Verified** — clean independent build, publication, compatibility, tests and CI evidence recorded.

A missing source directory in this repository does not prove Migrated or Verified. A merged transfer PR does not prove a published artifact or migrated consumers.

## 6. Required evidence for each extracted capability

For every capability repository, record:

- canonical repository and source commit;
- Maven reactor roots, GAVs, parents and published artifacts;
- public Java APIs, SPIs, REST/RPC endpoints and event schemas;
- compile, runtime, optional, test and dependency-management relationships;
- in-repository and external consumers;
- persistence tables, migrations, transaction ownership and tenant isolation;
- outbox/inbox, idempotency, replay and audit behavior;
- unit, integration, architecture and contract tests;
- CI workflow, clean build command and published release;
- migration state and compatibility/migration notes.

## 7. M0-B / M0-C / M0-D / M0-E acceptance status

- [x] Inspect the recursive Git tree and establish the live POM count.
- [x] Identify candidate Core and Common aggregator POMs.
- [x] Inspect Core parent and aggregator declarations.
- [x] Identify the stale Common parent relative paths.
- [x] Identify Core module paths that escape the repository.
- [x] Record the discrepancy between the old source-root matrix and the live tree.
- [ ] Run the static audit script in a full checkout and verify unique BOM GAVs and module paths.
- [ ] Run `tests/architecture/test_maven_bom_ownership.py` (also wired into the dedicated GitHub Actions workflow).
- [x] Confirm Core aggregates only in-repository modules and includes canonical `core/tenancy/`.
- [x] Relocate Application Platform to its own optional Core reactor without adding it to the base Core reactor.
- [x] Align Common, Tenancy, Quantity and Scheduling BOM parent coordinates/relative paths with their actual parent POMs.
- [x] Assign distinct GAVs to Common, Tenancy, Quantity and Scheduling BOMs; retain Core `numou-bom`.
- [x] Scope each capability BOM to artifacts owned by that capability and include it in its reactor.
- [ ] Verify publication history and consumer imports before release.
- [ ] Run Maven validation on Core, Common, Tenancy, Quantity and Scheduling reactors.
- [ ] Generate effective POMs and the resolved dependency graph.
- [x] Reconcile Tenancy's canonical location in the live path inventory.
- [ ] Reconcile all other capability repository migration states.
- [ ] Verify clean independent builds, publication and consumers before changing source ownership.

## 8. Safety constraints

- Do not delete, relocate or rename source modules during this inventory milestone.
- Do not add placeholder Maven dependencies for unpublished artifacts.
- Do not make Core depend on all capability repositories.
- Keep the Core `numou-bom` coordinate stable; capability BOMs use distinct artifactIds. Any future published-coordinate change requires consumer inventory and a compatibility plan.
- Do not mark a capability Migrated or Verified without independent repository and consumer evidence.
- Do not claim Maven validation, tests or CI passed until run results are available.

## 7. December 2026 Common ownership reconciliation

The 2026-12-16 live-tree review supersedes the earlier assumption that every directory under `common/` belongs to the Common Maven reactor. `common/pom.xml` includes only `bom`, `analytics`, and `numou-communication`; `agent-integration`, `quantity`, and `scheduling` are present but not aggregated. The agent-integration leaf POM references the removed `core/framework/pom.xml` path. Quantity and Communication destination repository acceptance could not be verified during this audit, and Workforce does not yet contain the Scheduling module. Therefore these source trees remain pending reconciliation, not accepted migrations. See [Core/Common Ownership Audit — M2](CORE-COMMON-OWNERSHIP-AUDIT.md) for per-directory decisions and the destructive cleanup gates.



## 9. December 2026 Quantity and Communication transfer status

M5 checked the live Common source trees against the destination repositories. Both `andalus-ai/numou-quantity` and `andalus-ai/numou-communication` are empty repositories with no source, POM, tests, CI or published artifacts. Therefore both source implementations remain in `numu`. Quantity remains a separate nested reactor outside Common; Communication remains a Common reactor child and is still managed by the Common BOM. Do not change either source location or artifact ownership until clean destination builds, tests, publication and consumer migration are evidenced. See [M5 transfer status](COMMON-CAPABILITY-TRANSFER-STATUS-M5.md).

## 8. December 2026 Developer Platform reconciliation

The live `developer-platform/` tree contains only the API Catalog M5l milestone specification; it has no Maven module or aggregator. The former Developer Platform workflow referenced removed `core/framework` paths, absent local Identity/Document Storage modules and a missing `developer-platform/pom.xml`. That workflow was removed rather than replaced with a placeholder build. No Developer Platform Maven build or tests are claimed. See [Developer Platform Ownership and Build Boundary](DEVELOPER-PLATFORM-OWNERSHIP.md) for the capability map, M5l constraints and criteria for introducing a real reactor.


## Scheduling capability ownership — M6 (2026-12-20)

Scheduling is an independent, resource-agnostic capability, not Workforce-owned. The Workforce repository explicitly keeps canonical Scheduling ownership external and consumes it through public contracts; it may contribute workforce-specific constraints and worker/resource references. The current `common/scheduling` source has a five-module nested Maven reactor, 35 Java files and two visible test classes, but only in-memory adapters and no established dedicated CI/publication. No dedicated destination repository was found in the organization search. Preserve the source; do not move it into Workforce. See [Scheduling Ownership Reconciliation — M6](SCHEDULING-OWNERSHIP-RECONCILIATION-M6.md).
## 10. December 2026 Analytics ownership reconciliation

The current `common/analytics` reactor contains only `numou-analytics/domain`. The domain GAV is `tech.kayys.numou:numou-analytics-domain:0.1.0-SNAPSHOT`, inheriting through `numou-analytics` and depending on `numou-foundation`. Nine production Java source files model Dashboard, KPI and Report definitions/identifiers/value objects; no visible tests, application, SPI, adapter, persistence, API contract or Analytics CI workflow was found. The Common reactor includes Analytics and the Common BOM manages its domain artifact.

No `numou-analytics` destination repository or matching package/GAV consumer was found in the accessible organization searches. This is incomplete search evidence, not proof of no consumers. Analytics is a business capability, not a neutral Common primitive, but the current implementation is not a complete standalone capability. Preserve source/reactor/BOM until a canonical destination, source/test parity, independent CI/build, publication and consumer migration are verified. See [Analytics Ownership Reconciliation — M7](ANALYTICS-OWNERSHIP-RECONCILIATION-M7.md).


## 11. December 2026 Common reactor removal readiness — M8

The Common reactor is **not removable**. `common/pom.xml` still includes `bom`, `analytics` and `numou-communication`; the Common BOM manages both `numou-analytics-domain` and `numou-communication-domain`. M7 retained Analytics because no accepted destination or migration evidence exists.

Communication is one domain artifact (`tech.kayys.numou:numou-communication-domain:0.1.0-SNAPSHOT`) with ten production Java files for Message, Notification, Template, identifiers and value objects. No visible tests, application/SPI/adapter/persistence modules or dedicated CI were found. Its destination repository `andalus-ai/numou-communication` exists but has size 0 and no source/build/release evidence. No matching consumer references appeared in scoped code search; absence is not proof of no consumers.

Keep Communication source, Common reactor inclusion and BOM entry unchanged. Do not remove `common/pom.xml` or `common/bom`. The Common removal gate requires every aggregated capability to have an authoritative owner, complete source/test transfer, independent build/CI, published artifacts and verified consumer migration, followed by a fresh full-repository dependency and Maven reactor audit. See [Common Reactor Removal Readiness — M8](COMMON-REACTOR-REMOVAL-READINESS-M8.md).
