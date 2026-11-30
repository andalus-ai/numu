# Core Dependency Matrix — M0

- **Status:** Logical ownership and dependency policy; exact Maven edges pending extraction from effective POMs
- **Repository:** `andalus-ai/numu`
- **Related:** `CORE-MODULE-INVENTORY.md`, `DOMAIN-CAPABILITY-MATRIX.md`, `CAPABILITY-PACKAGING-AND-COMPOSITION.md`

## 1. Purpose

This matrix states which cross-repository relationships are permitted and which repository owns the relevant invariant. It is not a substitute for a generated Maven dependency graph. No exact artifact edge should be asserted until the source and destination POMs, published coordinates and consumer imports have been inspected.

## 2. Core boundary

| Core area | Owns | May expose | Must not own |
|---|---|---|---|
| Framework / Foundation | Shared technical framework, neutral primitives, build conventions, event/reliability infrastructure and platform contracts | Versioned Foundation APIs, SPIs, BOM and parent artifacts | Business lifecycle owned by extracted capabilities |
| Tenancy | Tenant lifecycle, hierarchy, membership association, tenant configuration, provisioning state and tenant context | Tenant context and lifecycle contracts/events | Person registry, credentials, authorization policy or business-domain state |
| Application composition | Runtime selection, capability descriptors/resolution, installation/provisioning orchestration | Composition APIs and capability metadata contracts | A second implementation of capability business rules |
| Shared integration infrastructure | Provider-neutral transport, observability and reliability mechanisms where already owned by Core | Adapter SPIs and infrastructure contracts | Capability-specific decisions and data ownership |

## 3. Capability ownership and allowed integration

| Provider | Consumer(s) | Permitted integration | Forbidden coupling |
|---|---|---|---|
| Identity | Security, Customer, Commerce, Finance, Supply Chain, Logistics, Mobility, Workforce | Stable person/organization/party/subject identifiers and public identity contracts | Duplicated person master, private identity entities or direct Identity database access |
| Tenancy (Core) | All capability repositories and runtimes | Tenant context, tenant lifecycle contracts and membership references | Treating tenant membership as an implicit role grant; direct writes to Tenancy tables |
| Security | All protected capabilities and runtimes | Authentication/session and authorization SPI/application contracts; subject + tenant + action + resource policy context | Duplicated credentials, permission evaluation or private Security persistence access |
| Finance | Commerce, Customer, Supply Chain, Logistics, Mobility, Workforce and applications | Payment, wallet, ledger, billing and settlement application contracts; source references and idempotent commands | Direct ledger/wallet/payment table writes or copied financial invariants |
| Commerce | Customer, Supply Chain, Logistics and applications | Order, product, pricing, offer and sales-channel contracts/events | Commerce taking inventory authority, payment execution or shipment custody |
| Customer | Commerce, Support and applications | Customer lifecycle and CRM contracts; references to canonical Identity subjects | Customer owning canonical person/organization identity |
| Supply Chain | Commerce, Logistics, Finance and applications | Inventory availability/reservation, procurement, warehouse and fulfillment contracts | External mutation of inventory tables or ownership of shipment/driver lifecycle |
| Logistics | Commerce, Supply Chain, Customer and applications | Shipment/consignment, tracking, custody, dispatch and delivery contracts/events | Logistics owning inventory authority, driver identity or financial ledger |
| Mobility | Workforce, applications and transport products | Driver/fleet/trip/location operational contracts | Duplicated person identity, wallet/ledger or generic shipment lifecycle |
| Workforce | Identity, Finance, Mobility and applications | Employment/worker lifecycle, attendance, scheduling and workforce allocation contracts | Canonical person identity, authentication or payroll ledger ownership |

## 4. Cross-cutting contract requirements

Every cross-repository command or event must carry the context needed by the operation, as applicable:

- tenant identifier and stable actor/subject reference;
- aggregate/source identifier and revision;
- event/command identifier and schema version;
- correlation and causation identifiers;
- occurred-at timestamp and producer identity;
- idempotency key or deduplication identity for side effects.

Contracts must not expose persistence entities. Consumers must not rely on another repository's tables. Breaking changes require a compatibility and migration plan.

## 5. Dependency direction

Preferred compile-time dependency direction:

```text
Host application / runtime
  -> selected capability public application contract
       -> capability domain
       -> capability-owned ports

Selected adapters
  -> contracts they implement

Remote consumer
  -> versioned API / event contract
  -> provider transport adapter
```

Core publishes reusable platform contracts and build metadata. It must not become a compile-time aggregator of all nine capability implementations. A host application selects the capabilities it needs and owns their composition.

## 6. Maven and BOM policy

1. The shared `numou-parent` and platform `numou-bom` remain sourced from Core as documented in the Domain Capability Matrix and Maven Repository Extraction Strategy.
2. Each capability repository owns its root reactor and unique capability BOM.
3. A capability root inherits the published parent with an empty `relativePath`; no destination build may reach into Core using a relative parent path.
4. A capability BOM imports only published prerequisite BOMs and manages the capability's own artifacts.
5. The Core platform BOM must not import every capability BOM by default.
6. Optional adapters (JDBC, REST, Kafka, cloud SDKs, provider clients) must not leak into domain/application consumer classpaths.
7. Preserve current groupId/artifactId/package coordinates until a separate compatibility migration is approved.
8. No dependency edge is considered satisfied merely because a locally installed snapshot exists; verify resolution in a clean environment.

## 7. Edges that require explicit review

- **Identity ↔ Security:** Identity is canonical subject/person/organization ownership; Security owns credentials, sessions and authorization. Use stable subject references and public SPI contracts. Avoid cyclic implementation dependencies.
- **Core Tenancy ↔ Identity:** Tenancy stores membership association to an identity subject; it does not own the identity record. Confirm whether the integration is identifier-only or a narrow public contract before introducing compile-time dependency.
- **Finance ↔ Commerce:** Commerce owns sale/order facts; Finance owns payment and accounting execution. Use source references, idempotent commands and durable events.
- **Commerce ↔ Supply Chain:** Commerce owns order lifecycle; Supply Chain owns inventory and fulfillment. Preserve reservation idempotency and release semantics.
- **Supply Chain ↔ Logistics:** Fulfillment handoff must not transfer inventory ownership or shipment custody implicitly. Define explicit handoff and revision semantics.
- **Logistics ↔ Mobility:** Logistics owns parcel/shipment lifecycle; Mobility owns driver/fleet/trip operations. Use dispatch/assignment contracts without sharing mutable aggregates.
- **Workforce ↔ Mobility:** Workforce owns worker/employment lifecycle; Mobility owns trip/driver operations. Driver identity is a reference, not a second worker master.
- **Customer ↔ Identity:** Customer owns relationship lifecycle; Identity owns canonical party/person/organization identity. Customer records reference identity IDs.
- **Social Graph adapter:** Security's adapter must depend on the shared graph contract/provider; it must not relocate or duplicate graph-domain ownership.

## 8. Verification required to turn this into an exact dependency matrix

- [ ] Run Maven effective-POM for each reactor and capture parent/BOM/dependency management.
- [ ] Extract all internal artifact dependencies and classify scope.
- [ ] Extract package-level imports between capability roots.
- [ ] Detect cycles at artifact and package levels.
- [ ] Map each dependency to a published artifact and release version.
- [ ] Verify optional adapter dependencies are not transitively required by domain/application artifacts.
- [ ] Run clean builds of each destination without local monorepo artifacts.
- [ ] Add architecture tests for forbidden private-package and persistence dependencies.

Until these checks are complete, this document records intended logical dependencies, not observed Maven edges.
