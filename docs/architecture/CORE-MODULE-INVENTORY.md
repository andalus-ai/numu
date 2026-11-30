# Core Module Inventory — M0

- **Status:** Initial evidence-based inventory; reconciliation required
- **Repository:** `andalus-ai/numu`
- **Branch:** `chore/core-repository-consolidation-m0`
- **Authority:** `AGENTS.md`, `docs/architecture/DOMAIN-CAPABILITY-MATRIX.md`, and `docs/architecture/CAPABILITY-PACKAGING-AND-COMPOSITION.md`

## 1. Purpose

This inventory identifies which source roots are intended to remain in Numou Core, which roots are assigned to the initial nine capability repositories, and which roots are deferred or need a split review.

It is a migration-control document, not proof that a source root has already moved. The capability matrix records an observed source-tree snapshot dated 2026-11-12. The source-root counts below are inherited from that snapshot and must be refreshed against the current branch before any source deletion, reactor edit, or migration acceptance.

## 2. Core ownership decision

`andalus-ai/numu` is the canonical owner of:

- `core/framework/`: shared framework, build conventions, Foundation, common technical infrastructure, platform integration and composition infrastructure.
- `tenancy/`: tenant lifecycle, tenant context, membership-in-tenant, provisioning and isolation contracts.

The shared Maven parent and platform BOM are sourced from Core. Foundation artifacts remain owned by Core until a separately approved Foundation extraction. Do not create a competing Tenancy implementation in `numou-tenancy`; the matrix identifies that repository as historical/staged only.

## 3. Initial source-root inventory

The following counts and source roots are the matrix's observed M0 snapshot, not a fresh live filesystem scan.

| Destination | Observed source roots | POM count | Inventory disposition |
|---|---|---:|---|
| Core | `core/framework/`, `tenancy/` | Tenancy: 6; framework count not stated | Retain canonical platform and tenancy ownership |
| numou-identity | `identity/`, `organization/` | 11 | Target extraction; verify party, organization and tenant-membership boundaries |
| numou-security | `security/` | 14 | Staged transfer; independent build/publication/consumer acceptance pending |
| numou-finance | `finance/`, `budget/` | 85 | Target extraction; inventory financial primitives, budgets and consumers |
| numou-commerce | `commerce/`, `product/` | 57 | Target extraction; preserve catalog/product and commerce lifecycle ownership |
| numou-customer | `crm/`, `support/` | 11 | Target extraction; review support/ticketing boundary and Identity references |
| numou-supply-chain | `supply/` | 19 | Target extraction; inventory inventory, purchasing, fulfillment and warehouse |
| numou-logistics | `logistics/` | 6 | Target extraction; split fleet/driver ownership from shipment/courier ownership |
| numou-mobility | `mobility/`, `transport/` | 21 | Target extraction; keep scheduled passenger transport distinct from parcel shipment |
| numou-workforce | `workforce/`, `talent/` | 17 | Target extraction; verify talent/recruitment and marketplace boundaries |

## 4. Deferred and split-review roots

| Source root | Decision | Required follow-up |
|---|---|---|
| `geo/` | Deferred shared Foundation contract | Define provider-neutral geo primitives separately from mobility location/trip behavior |
| `vehicle-service/` | Deferred industry extension | Keep workshop/service-order lifecycle distinct from fleet operations |
| `asset/` | Deferred asset-management capability | Decide shared asset ownership without conflating it with inventory |
| `automotive-parts/`, `automotive-parts-purchasing/` | Deferred automotive extension | Reuse Supply Chain contracts; preserve automotive-specific policies |
| `restaurant/`, `hospitality/` | Deferred industry extensions | Compose Commerce, Finance, Workforce and reservation contracts |
| `reservation/`, `events/`, `attendee/` | Deferred capability decision | Define booking, admission entitlement and attendee lifecycle ownership |
| `corporate/` | Deferred corporate governance extension | Review against canonical Identity Organization |
| `feedback/`, `survey/`, `notification/`, `documents/`, `document/`, `workspace/`, `project/`, `queue-management/`, `developer-platform/`, `application-platform/`, `agent-integration/` | Deferred | Remain in Core until a later ownership decision and migration plan |
| `transport/` | Mobility target, distinct sub-capability | Preserve passenger transport semantics and contracts |
| `talent/` | Workforce target, distinct sub-capability | Preserve talent/recruitment lifecycle and marketplace contracts |

Social Graph is a shared platform concern in the current matrix and is not to be absorbed into Identity or Security merely because an adapter exists in Security. The matrix specifically notes a `social-graph-adapter` under Security as adapter code, not graph-domain ownership.

## 5. Migration status vocabulary

Use only these states in subsequent inventory updates:

1. **Not inventoried** — source path and consumers not yet enumerated.
2. **Inventoried** — source modules, Maven coordinates and consumers recorded.
3. **Staged** — destination contains a transfer, but acceptance gates are incomplete.
4. **Migrated** — source is no longer authoritative and consumers use destination contracts.
5. **Verified** — clean independent build, publication, compatibility, tests and CI evidence recorded.

A directory copy or merged transfer PR is not equivalent to Migrated or Verified.

## 6. Required per-module evidence

For every Maven module in each source root, record:

- source path, `pom.xml`, groupId, artifactId, version, packaging and parent;
- destination repository and destination artifact/module;
- all in-repository and known external consumers;
- compile, runtime, optional and test dependencies;
- public Java APIs, SPIs, REST/RPC endpoints and event schemas;
- persistence tables, migrations, transaction ownership and tenant isolation;
- outbox/inbox, idempotency, replay and audit behavior;
- unit, integration, architecture and contract tests;
- CI workflow and build command;
- migration state, source commit, destination commit/PR and release version.

Do not infer module-level dependencies from directory names or capability-level ownership. Inspect the POMs and source imports before recording an edge.

## 7. M0 acceptance gates

- [ ] Refresh source-root list and POM counts from the current branch.
- [ ] Enumerate every Maven reactor root and its aggregator modules.
- [ ] Export all Maven coordinates and parent relationships.
- [ ] Build a module-to-module dependency graph from effective POMs.
- [ ] Identify all references to the old relative parent path `../core/framework/pom.xml`.
- [ ] Identify modules whose dependencies are only available through the old monorepo reactor.
- [ ] Map database migrations, event contracts and API consumers for each extraction group.
- [ ] Reconcile staged Security and Tenancy copies against canonical source.
- [ ] Record exact migration state for each module and capability.
- [ ] Attach clean-build and CI evidence before changing source ownership.

## 8. Safety constraints

- Do not delete or relocate source modules during M0 inventory.
- Do not add placeholder Maven dependencies for unpublished artifacts.
- Do not add every capability BOM to the Core platform BOM.
- Do not make Core depend on all capability repositories.
- Do not change package names or artifact coordinates as part of inventory.
- Do not claim a repository migration is complete without satisfying the matrix's migration acceptance criteria.
