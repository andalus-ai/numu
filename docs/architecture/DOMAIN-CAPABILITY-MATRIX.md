# Numou Domain Capability Matrix

**Capability discovery:** see the [Numou Capability Catalog](../catalog/README.md) and its [machine-readable registry](../catalog/capabilities.json). This matrix remains authoritative for domain ownership, non-ownership, dependencies and migration decisions.

**Status:** Normative ownership and repository-boundary contract  
**Source repository:** `andalus-ai/numu`  
**Initial extraction wave:** Nine capability repositories plus the Core Platform in `andalus-ai/numu`  
**Architecture basis:** `AGENTS.md`, [ADR-003 — Reusable capability modules](ADR-003-reusable-capability-modules.md), and [Capability Packaging and Composition Contract](CAPABILITY-PACKAGING-AND-COMPOSITION.md)

## 1. Purpose and status semantics

This document defines the intended ownership of Numou business capabilities and the first repository extraction wave. It is the source of truth for deciding where new code belongs, which repository owns an invariant, and how repositories may integrate.

The matrix distinguishes three states:

- **Existing:** source code or an established contract has been observed in the monorepo. This does not imply production completeness.
- **Target:** the capability is assigned to a repository, but its implementation and source paths still require inventory/verification.
- **Deferred:** intentionally remains in the monorepo or a future repository until a later extraction wave is approved.

A repository name or directory name is not evidence that a capability is implemented. A capability is not considered migrated until its source, tests, build metadata, migrations, documentation, and dependency edges have been accounted for.

## 2. Initial repository portfolio

The initial extraction wave established the Core Platform and nine capability repositories. Follow-on repositories are approved individually after bounded-context review; they do not expand the ownership of an existing group by default. The first approved Supply Chain decomposition includes standalone Inventory, Procurement, Warehouse and Fulfillment repositories, each with an independent lifecycle. Tenancy remains in Core with Foundation.

| Repository | Capability group | Primary ownership | Key non-ownership |
|---|---|---|---|
| [numou-identity](https://github.com/andalus-ai/numou-identity) | Identity | Canonical people, organizations, principals, profiles, contact points, addresses and identity relationship references | Authentication policy, authorization decisions, tenant lifecycle, customer lifecycle |
| [numou-finance](https://github.com/andalus-ai/numou-finance) | Finance | Money-related business invariants, accounting, ledger, payment execution, wallet, billing, AR/AP, settlement, reconciliation, Syirkah finance | Commerce order lifecycle, source-domain earning facts, identity, security policy |
| [numou-security](https://github.com/andalus-ai/numou-security) | Security | Authentication, authorization, credentials, sessions, policies, roles/permissions, security audit and cryptographic/security services | Canonical identity records, tenant lifecycle, business ownership |
| [numou-commerce](https://github.com/andalus-ai/numou-commerce) | Commerce | Product/catalog, offer, pricing, promotion, cart, checkout, order, POS, merchant, marketplace and sales-channel lifecycle | Payment execution, accounting, inventory authority, customer identity |
| [numou-customer](https://github.com/andalus-ai/numou-customer) | Customer and CRM | Customer lifecycle, CRM, leads, opportunities, segmentation, customer interactions, consent, loyalty and customer 360 projections | Canonical person/organization identity, payment, order, inventory |
| [numou-supply-chain](https://github.com/andalus-ai/numou-supply-chain) | Supply Chain coordination | Cross-capability supply-chain coordination and integration across Inventory, Procurement, Warehouse, Fulfillment and Logistics | Must not absorb the authoritative lifecycle or persistence of independently extracted capabilities |
| [numou-manufacture](https://github.com/andalus-ai/numou-manufacture) | Manufacturing | Manufacturing definitions/routings, production orders, planning/dispatch, work-center execution, material consumption/output facts, genealogy and manufacturing quality disposition | Product master, stock ledger/reservations, procurement, generic project/workforce/asset lifecycle, financial ledger and shipment lifecycle |
| [numou-logistics](https://github.com/andalus-ai/numou-logistics) | Logistics | Shipment, parcel, cargo, courier, consignment, dispatch, delivery, tracking, custody, freight and proof of delivery | Fleet/driver master, inventory authority, payment/accounting execution |
| `andalus-ai/numu` Core Platform | Foundation + Tenancy | Shared kernel, Money and common primitives, tenant lifecycle, hierarchy, membership-in-tenant, tenant configuration, provisioning, isolation context and tenant lifecycle events | User/person identity, authentication/authorization policy, application entitlement |
| [numou-backup](https://github.com/andalus-ai/numou-backup) | Platform | Backup plans/executions, manifests/catalog, provider orchestration, restore planning and verification | Business data ownership, source-specific export/import invariants, identity/authorization policy, database/storage vendor implementations |
| [numou-mobility](https://github.com/andalus-ai/numou-mobility) | Mobility | Driver operations, fleet, vehicle, trip/ride, dispatch, fare policy, location, geofence and mobility operations | Canonical driver identity, financial wallet/ledger, generic shipment lifecycle |
| [numou-workforce](https://github.com/andalus-ai/numou-workforce) | Workforce | Employee/worker lifecycle, workforce profile, attendance, shift, scheduling, leave, skills, recruitment, performance and allocation | Canonical person identity, authentication, payroll ledger/accounting |

The initial nine capability destination repositories are separate from the Core Platform. The approved follow-on extraction repositories are tracked in the capability rows below and are not counted as part of that initial wave. `numou-tenancy` contains a historical/staged copy of `tenancy/` (75 source files; PR #1 merged), but the canonical owner is Core in `andalus-ai/numu`; do not develop or release a competing Tenancy capability from that repository. Keep the source `tenancy/` reactor in Core and reconcile the destination as transitional documentation/source staging. Security has a staged 172-file transfer in [numou-security PR #1](https://github.com/andalus-ai/numou-security/pull/1), including 12 Maven capability modules and a unique Security BOM; this is not yet an accepted migration until clean independent build, security tests, publication and consumer migration pass. Identity extraction remains pending. A staged copy is not an accepted migration: each destination must build independently, preserve contracts and data semantics, and have its consumers migrated.

## 3. Capability ownership matrix

| Capability | Owning repository | Owned responsibilities | Explicit boundary |
|---|---|---|---|
| Person and legal-entity identity | Identity | Person, organization, party, identifiers, identity lifecycle and relationships | Does not own customer, employee, supplier or driver business lifecycle |
| Principal and identity profile | Identity | Principal identity references, profile attributes, contact points, addresses, external identity links | Authentication factors and credentials are Security-owned |
| Social graph | Deferred shared platform / Foundation | Generic follow/connect/block graph engine, relationship graph queries, graph persistence and provider-neutral graph contracts | Identity supplies canonical subject references; domain-specific relationships such as supplier contracts or employee assignments remain in their business capability |
| Authentication | Security | Credential verification, password hashing/upgrade, MFA, authentication flows, session issuance/revocation, federation protocol security | Identity supplies canonical subject; Security does not become the person registry |
| Authorization | Security | RBAC, ABAC, permissions, policy evaluation, resource/action decisions and enforcement contracts | Tenant and resource context are inputs; Security does not own the resource's business state |
| Security audit | Security | Authentication/security events, policy decisions where appropriate, credential/security lifecycle audit | Business audit facts remain with their owning capability; shared audit transport may be a later Foundation capability |
| Tenant lifecycle | Core Platform (Tenancy) | Tenant creation, activation, suspension, hierarchy, membership association, tenant configuration and provisioning state | Identity owns the member subject; Security owns the authorization decision |
| Tenant isolation | Core Platform (Tenancy) | Tenant context contracts, tenant-scoped identifiers and isolation policy metadata | Storage enforcement remains in persistence adapters and must be verified with integration tests/RLS where applicable |
| Accounting | Finance | Chart of accounts, journal, posting, periods, close, financial statements, accounting policy and ledger integrity | Other groups request postings through contracts; no direct ledger-table writes |
| Money and financial primitives | Foundation initially; Finance owns financial semantics | Shared Money/value primitives stay in the existing Foundation owner until a deliberate Foundation extraction; financial account/balance/movement semantics belong to Finance | Do not introduce a second Money implementation in Finance or consumer groups |
| Payment execution | Finance | Payment intent/execution, method/provider integration, callback verification, refunds, reversals and payment status | Payment status is not wallet balance, invoice status or a journal entry |
| Wallet | Finance | Wallet accounts, balance policy, holds, immutable movements, idempotency, freeze/restriction and reconciliation | Consumer capabilities own their own eligibility, fare, credit or earning decisions |
| Billing and receivables/payables | Finance | Billing agreements/invoices, AR/AP obligations, allocation, collection and settlement scheduling | Source capability owns the underlying sale, booking, service or procurement fact |
| Revenue and spend coordination | Finance, subject to existing contract verification | Reusable orchestration only after proving shared invariants; source-linked evidence and reconciliation | Do not duplicate Billing revenue recognition, Budget, Purchasing, AP, Payment, Wallet or Accounting |
| Syirkah finance | Finance | Syirkah-specific financial agreements, allocations, profit distribution, liability settlement and accounting integration | General Syirkah/member/relationship identity is not automatically Finance-owned |
| Product and catalog | Commerce | Product/variant, catalog, offering, channel assortment and commercial availability projection | Physical stock quantity and reservation are Supply Chain-owned |
| Pricing and promotion | Commerce | Price lists, pricing rules, discount, coupon, promotion and offer evaluation | Tax and accounting recognition use Finance contracts/policies |
| Cart, checkout and order | Commerce | Cart, checkout orchestration, sales order lifecycle, returns initiation and order commercial snapshot | Payment execution belongs to Finance; inventory reservation belongs to Supply Chain |
| POS and omnichannel | Commerce | POS sale/session, terminal, branch sales configuration, channel orchestration, kiosk and sales-channel behavior | Branch is an organizational/location reference; inventory and payment authority remain in their owners |
| Marketplace and merchant | Commerce | Marketplace listing, merchant onboarding state, offer and marketplace order lifecycle | Merchant legal identity references Identity; merchant payout uses Finance |
| Customer and CRM | Customer | Customer lifecycle, leads, opportunities, sales pipeline, segmentation, interactions, campaigns, consent and loyalty | Customer is a business role/relationship, not a duplicate canonical person/organization registry |
| Customer 360 | Customer | Customer-centric projections and read models assembled from authorized source contracts/events | Must not become the authoritative database for order, invoice, shipment, support or identity state |
| Inventory | [numou-inventory](https://github.com/andalus-ai/numou-inventory) | Stock ledger, stock movement, reservations, replenishment, stock counts and availability | Commerce, Fulfillment and Warehouse request/consume inventory contracts; none may mutate the inventory ledger or reservation records |\n| Warehouse | [numou-warehouse](https://github.com/andalus-ai/numou-warehouse) | Physical warehouse topology and execution: receiving, putaway, locations, picking, packing, staging and dispatch tasks | Inventory owns stock/reservation truth; Logistics owns shipment and delivery lifecycle |
| Procurement and purchasing | [numou-procurement](https://github.com/andalus-ai/numou-procurement) | Requisition, sourcing, RFQ, supplier selection, purchase order and procurement lifecycle | Supplier canonical identity belongs to Identity; inventory receipt/stock posting belongs to Inventory; payable/payment belongs to Finance |
| Fulfillment | [numou-fulfillment](https://github.com/andalus-ai/numou-fulfillment) | Demand fulfillment coordination, requested quantities, allocation coordination, partial fulfillment/backorder coordination, reservation/work/shipment references and handoff orchestration | Inventory owns reservations and stock; Warehouse owns physical pick/pack/stage/dispatch execution; Logistics owns shipment, carrier, delivery and proof; originating domains own commercial demand |
| Manufacturing execution | Manufacture | Manufacturing definitions, routings/operations, production/work orders, dispatch, material consumption/output facts, genealogy and manufacturing quality | Supply Chain owns stock ledger/reservations/procurement; Product owns product master; Finance owns accounting/cost recognition |
| Shipment and courier | Logistics | Shipment/parcel/cargo/consignment lifecycle, carrier assignment, tracking, dispatch, delivery and proof | Logistics references customer, driver, vehicle, inventory and payment through contracts |
| Custody and discrepancy | Logistics | Custody handoff, scan/evidence, discrepancy, exception and claims workflow | Financial settlement is Finance-owned; source order remains Commerce-owned |
| Driver, fleet and vehicle | Mobility | Driver operational status, fleet, vehicle, trip/ride, availability, assignment and maintenance | Driver person/identity and employment relationship remain Identity/Workforce-owned |
| Geo and location | Mobility for mobility-specific semantics; neutral geo primitives remain Foundation pending extraction | Location updates, geofence, trip route and mobility-specific spatial operations | Do not force map provider, GPS precision or continuous tracking on every consumer; logistics may own shipment-specific route execution |
| Workforce | Workforce | Employee/worker engagement, workforce profile, attendance, shifts, leave, scheduling, skills, recruitment and performance | Person identity is Identity-owned; authorization is Security-owned |
| Payroll integration | Workforce + Finance | Workforce calculates/exports approved compensation inputs; Finance owns payment and accounting posting | Do not create a second payroll ledger or financial transaction model |
| Feedback and survey | Deferred | Keep current owner in monorepo pending later group decision | Do not assign to Customer merely because feedback may be customer-submitted |
| Developer portal and Iket integration | Deferred | Keep current developer-platform ownership until a dedicated repository is approved | Iket remains independent; integrate through stable APIs/contracts |
| AI, agents and MCP | Deferred | Keep current AI/tooling ownership pending a later repository | Agents use normal authenticated and authorized capability contracts |
| Workspace, knowledge and project management | Deferred | Keep current workspace/project ownership pending a later repository | Industry project semantics must not leak into neutral project/workspace domains |
| Content, documents and storage | Deferred | Keep current content/document ownership pending a later repository | Business capabilities own document references and access intent, not binary storage internals |
| Messaging | [numou-messaging](https://github.com/andalus-ai/numou-messaging) | Durable conversations, participants, message history, revisions, reactions, read cursors and attachment references | Does not own notification inbox/preferences or push/email/SMS provider delivery |
| Notification | [numou-notification](https://github.com/andalus-ai/numou-notification) | Recipient-facing notification intent, persistent inbox, recipient resolution, channel routing/preferences, templates, device endpoints and delivery orchestration | Does not own conversations/message history, business events, identity, tenant lifecycle, authorization policy or provider credentials |
| Data and analytics | Deferred | Keep current reporting/analytics ownership pending a later repository | Analytics is not the operational source of truth |
| Application platform/runtime | Deferred | Keep current runtime/control-plane ownership pending a later repository | Control plane resolves/composes capabilities; it does not duplicate capability business logic |
| Industry extensions | Deferred | Construction, hospitality, government, agriculture, events, field service and other verticals remain in the monorepo until separately assigned | Industry modules compose the nine capability groups and Core; they do not become generic platform owners |

## 4. Cross-repository dependency and contract rules

### 4.1 Dependency direction

1. Foundation and Tenancy remain in the `andalus-ai/numu` Core Platform. Extract only the nine capability repositories in this wave; do not create a separate Tenancy owner.
2. Tenancy is a Core Platform capability; Identity and Security are separate bounded contexts. Their integration is through stable subject, tenant-context and authorization contracts.
3. Business capabilities depend on public contracts, not another repository's private packages, persistence entities, database schema or internal implementation.
4. Finance is the sole owner of financial ledger, wallet, payment execution and accounting invariants.
5. Commerce owns sales/order lifecycle; Supply Chain owns inventory and procurement; Logistics owns shipment lifecycle; Mobility owns driver/fleet/trip operations; Workforce owns employment/worker operations; Customer owns customer relationship lifecycle.
6. Avoid cyclic compile-time dependencies. Where two capabilities need to collaborate, use a narrow port, published contract, versioned event or composition adapter.
7. Runtime topology is not implied by repository boundaries. Each capability remains usable in-process in a modular monolith or remotely through an API/event adapter.

### 4.2 Identity, tenancy and security integration

- Identity issues stable subject/person/organization identifiers and owns their lifecycle.
- Tenancy associates an identity subject with tenant membership and tenant lifecycle.
- Security authenticates a subject and evaluates authorization using subject, tenant, action, resource and policy context.
- A tenant membership is not a role grant by itself unless an explicit Security policy says so.
- A tenant identifier, object identifier or capability manifest is never proof of authorization.
- Do not duplicate password hashes, MFA secrets, permission policy or tenant membership state in business repositories.

### 4.3 Finance integration

- Business capabilities publish source facts and request financial actions through Finance application contracts.
- Payment execution, wallet movements, accounting journals and invoice/receivable state keep distinct identifiers, lifecycles and idempotency scopes.
- A successful payment does not itself prove that a journal was posted; a wallet movement is not automatically a balanced journal entry.
- Financial posting uses explicit source references, tenant/actor/correlation context and durable idempotency.
- Reconciliation and outbox/inbox delivery guarantees must survive extraction.

### 4.4 Events and API contracts

Cross-repository messages must carry, where applicable:

- stable event/contract name and schema version;
- tenant identifier and actor/principal reference;
- aggregate/source identifier and revision;
- event identifier, correlation and causation identifiers;
- occurred-at timestamp and producer identity;
- idempotency key or deduplication identity for side-effecting commands.

Do not publish persistence entities as integration events. Do not rely on shared database tables as an integration contract. Breaking changes require an explicit compatibility/migration plan.

## 5. Maven and artifact ownership rules

The repository extraction does not require changing every Java package or artifact coordinate immediately. Existing coordinates are preserved until a separately reviewed compatibility migration is ready.

- Each destination repository will own its own Maven reactor/aggregator and capability BOM.
- The existing shared framework parent and Foundation artifacts remain in their current source repository until a deliberate Foundation extraction is approved.
- No destination may use a relative Maven parent path into the source monorepo.
- Cross-repository dependencies must resolve from a published artifact repository or an explicitly configured development repository; local reactor success alone is insufficient.
- Group BOMs manage versions for their own artifacts and only import prerequisite BOMs that actually exist and are published.
- Do not create placeholder dependency entries for artifacts that have not been migrated/published.
- Keep adapter artifacts optional. Domain/application consumers must not pull JDBC, REST, Kafka, Quarkus or cloud SDK dependencies by default.
- Use Java 21 compatibility unless an existing capability has an explicitly documented and approved runtime requirement.
- Test fixtures and examples are not production runtime dependencies.

## 6. Migration inventory requirements

Before moving a capability, record the following for every source module:

| Inventory field | Required evidence |
|---|---|
| Source path | Exact directory and module POM in `andalus-ai/numu` |
| Maven identity | Group ID, artifact ID, version, packaging and parent |
| Destination | One of the nine capability repositories above, or Core Platform for Foundation/Tenancy |
| Target module | Proposed artifact and package ownership |
| Source consumers | All reactor modules and external consumers referencing it |
| Dependencies | Internal and third-party dependencies, classified as API/runtime/test |
| Persistence | Tables, migrations, repositories, transaction boundaries and tenant isolation |
| Events | Published/consumed event names, schemas, outbox/inbox and replay behavior |
| API | REST/RPC endpoints, DTOs, compatibility and security behavior |
| Tests | Unit, integration, architecture and contract tests |
| Documentation | ADRs, capability docs, runbooks and examples |
| Migration state | Not inventoried / inventoried / staged / migrated / verified |

A module may be split only when its invariants and public contracts can be separated safely. If a module contains multiple capability owners, first create a reviewed split plan; do not assign the whole directory based on its name.

## 7. Migration sequence for Core plus nine capability repositories

The sequence below is an ordering constraint for dependency safety, not a claim that the work is complete.

1. **M0 — Inventory and contract freeze:** enumerate all Maven reactors and modules; map every source path, consumer, persistence migration, event and API. Record existing artifact coordinates and identify shared-parent dependencies.
2. **M1 — Core Tenancy consolidation, Security, then Identity:** Keep the existing `tenancy/` source reactor in Core and align its parent/BOM/build with Foundation. Do not transfer it again. Security depends on shared Foundation/Cache/Observability/Social Graph artifacts; Identity and Organization consume Security SPI/application/vault contracts and therefore follow Security.
3. **M2 — Finance:** extract financial primitives' consumers carefully, accounting, payment, wallet, billing, Syirkah and settlement without duplicating Money or financial invariants.
4. **M3 — Supply Chain and Commerce:** establish order-to-inventory contract and preserve stock reservation/idempotency semantics.
5. **M4 — Customer:** migrate customer/CRM ownership and replace duplicate person/organization models with Identity references.
6. **M5 — Logistics and Mobility:** preserve shipment/custody and driver/fleet/trip boundaries; keep wallet and inventory ownership external.
7. **M6 — Workforce:** integrate canonical Identity and Finance contracts; preserve attendance and payroll-related behavior.
8. **M7 — Compatibility and decommission:** verify all consumers use published contracts, remove obsolete source copies only after proof, and update monorepo composition/build documentation.

A milestone can be reordered only after dependency analysis demonstrates that its prerequisites are satisfied. Keep the work in substantial milestone pull requests rather than one PR per small module.

## 8. Migration acceptance criteria

A capability is **migrated** only when all applicable criteria pass:

- [ ] Source modules and all consumers are inventoried.
- [ ] Destination repository contains the complete intended source, tests, resources, migrations and documentation.
- [ ] Git history is preserved where practical, or source commit/path provenance is recorded.
- [ ] Maven builds without a relative path into `andalus-ai/numu`.
- [ ] Public artifacts are published/resolvable at the intended coordinates.
- [ ] No duplicate authoritative implementation remains active in the monorepo.
- [ ] Cross-repository dependencies use public contracts and do not form cycles.
- [ ] Tenant isolation, authentication and authorization guarantees are preserved.
- [ ] Idempotency, transaction boundaries, outbox/inbox, replay and audit semantics are preserved where applicable.
- [ ] API/event/persistence compatibility and data migration are documented and tested.
- [ ] CI runs the affected unit, integration, architecture and contract tests.
- [ ] The source monorepo's composition and CI are updated to consume the extracted artifacts.
- [ ] A migration report records commit, PR, artifact versions, tests and remaining limitations.

A repository being created, a directory being copied, or a README being added is not migration completion.

## 9. Deferred repository groups

The following are intentionally out of scope for the current Core-plus-nine-repository wave. Their current ownership remains in the monorepo until a later matrix revision assigns them to a new repository:

- Foundation and framework;
- Workspace and project management;
- Communication and notification;
- Content, documents and storage;
- Developer platform and Iket integration;
- AI, agents and MCP;
- Data, reporting and analytics;
- Application platform and runtime;
- Feedback and survey;
- Industry extensions (construction, hospitality, government, agriculture, education, healthcare, events, queue and field service).

Do not create these repositories or move their code as part of the current wave.

## 10. Governance

- This matrix is normative for new code and migration decisions.
- Ownership changes require an update to this matrix and, when durable architecture decisions change, an ADR.
- A repository owner may propose changes but may not silently take over another capability's invariant.
- Every migration PR must identify the affected matrix rows and explain any deviations.
- The monorepo remains the source of truth for modules not yet migrated; destination repositories become authoritative only after migration acceptance criteria are met.
- Do not delete or disable source modules until consumers, releases, persisted data, deployment manifests and rollback paths have been verified.



## 11. Observed monorepo source-root mapping (M0 initial inventory)

The source repository tree was inspected on 2026-11-12. The following are observed top-level Maven roots and POM counts, not a statement that every artifact is ready to publish. The exact transitive consumer/dependency graph, migrations, and package-level ownership still require review.

| Destination | Observed source roots | POM count | Notes |
|---|---|---:|---|
| numou-identity | `identity/`, `organization/` | 11 | Organization contains Organization, OrganizationUnit, membership, invitation and party-association models. Verify tenant-membership distinctions before moving. |
| numou-finance | `finance/`, `budget/` | 85 | Finance includes accounting, billing, payment, Syirkah, tax, wallet, treasury and subscription finance. Budget is a separate current reactor root and must be dependency-audited. |
| numou-security | `security/` | 14 | Includes security-vault modules and a `social-graph-adapter`; the latter is not social-graph domain ownership and requires relocation/re-wiring review. |
| numou-commerce | `commerce/`, `product/` | 57 | Commerce includes POS, offering, pricing, promotion, marketplace, affiliate, kiosk, omnichannel and subscription modules. Product is a separate current root. |
| numou-customer | `crm/`, `support/` | 11 | CRM and reusable support/ticketing are separate current roots; confirm support case/customer references use Identity IDs. |
| numou-supply-chain | `supply/` | 19 | Contains inventory, purchasing, fulfillment and warehouse. |
| numou-logistics | `logistics/` | 6 | Current aggregator includes fleet and courier modules. Fleet/driver ownership must be separated from shipment/courier ownership before extraction. |
| Core (`andalus-ai/numu`) | `tenancy/` | 6 | Tenant lifecycle, SPI, application and adapter; remains in the Core reactor. |
| numou-mobility | `mobility/`, `transport/` | 21 | Mobility is ride-hailing/driver/ride/pricing. Transport is a distinct scheduled passenger-transport capability and should remain a separately named module inside this repository if its contracts fit. |
| numou-workforce | `workforce/`, `talent/` | 17 | Workforce includes HRIS/leave and workforce domain/application/adapters. Talent is a separate talent/recruitment/work marketplace capability; verify it does not duplicate Customer marketplace or Identity profiles. |

### 11.1 Explicitly deferred or split-review roots

| Source root | Current decision | Reason |
|---|---|---|
| `core/framework/` | Core Platform | Shared parent, technical platform, Foundation, plugin, runtime, workflow, events, reliability and social-graph domain. Keep `tenancy/` in the same Core repository; do not copy either root into capability repositories. |
| `geo/` | Deferred Foundation/geo contract | Provider-neutral geographic primitives should not be silently owned by Mobility. Mobility may own its location/trip behavior and adapters. |
| `vehicle-service/` | Deferred industry/vehicle-service extension | Workshop/service-order capability is not the same invariant as fleet/vehicle assignment. |
| `asset/` | Deferred asset-management capability | Asset lifecycle may be shared by multiple industries; do not assume Supply Chain inventory is its owner. |
| `automotive-parts/`, `automotive-parts-purchasing/` | Deferred automotive extension | Industry-specific catalog and procurement policies; reuse Supply Chain contracts. |
| `restaurant/`, `hospitality/` | Deferred industry extensions | Restaurant operations and hospitality workflows compose Commerce, Finance, Workforce and Reservation contracts. |
| `reservation/`, `events/`, `attendee/` | Deferred reservation/events capability | Reservation and admission entitlement semantics need an explicit owner; do not absorb into Commerce order or Customer. |
| `corporate/` | Deferred corporate governance extension | Company registry/compliance semantics need review against Identity Organization before assignment. |
| `organization/` | Assigned to Identity, with contract review | Canonical Organization and Party association belong with Identity; workforce-specific org chart projections remain Workforce-owned. |
| `transport/` | Assigned to Mobility as a separate passenger-transport sub-capability | Its POM describes scheduled passenger transport, not parcel/cargo shipment. |
| `talent/` | Assigned to Workforce as a separate talent capability | Recruitment/talent lifecycle is workforce-adjacent; preserve marketplace-specific contracts. |
| `feedback/`, `survey/`, `notification/`, `documents/`, `document/`, `workspace/`, `project/`, `queue-management/`, `developer-platform/`, `application-platform/`, `agent-integration/` | Deferred | Outside the nine-repository capability extraction wave. |

### 11.2 Source-root extraction is not a blind directory copy

The current roots inherit `tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT` through relative paths to `../core/framework/pom.xml`. That parent path will not exist in the new repositories.

Before a source root is moved:

1. Replace the relative parent with a published parent artifact or a repository-local parent whose version is released and independently resolvable.
2. Replace same-reactor assumptions with published dependency coordinates or narrow public contracts.
3. Remove modules from the source reactor only after the destination build and source consumer migration are verified.
4. Preserve existing package names and artifact coordinates initially unless a separate compatibility plan explicitly changes them.
5. Keep capability-specific Maven BOMs, but do not invent dependencies for artifacts that are not yet published.
6. Preserve schema migrations, SQL resources, tests, fixtures and operational documentation.
7. Run destination builds in a clean environment, not only against locally installed artifacts from the old monorepo.

This inventory corrects the earlier assumption that all target repositories can be populated by copying a single similarly named directory: several groups require multiple source roots, and some roots require splitting or explicit deferral.


## 12. Shared Maven parent and capability BOM rule

The extraction foundation uses a repository-neutral shared parent:

- Parent: `tech.kayys.numou:numou-parent`, sourced from `core/framework/parent/pom.xml`.
- Platform BOM: `tech.kayys.numou:numou-bom`, sourced from `core/framework/bom/pom.xml`.
- Foundation artifacts remain owned by the current Numou source repository until a later Foundation extraction is approved.

Capability root aggregators must inherit from the published `numou-parent` with an empty `relativePath`, import the published platform BOM, and declare only their own modules. Capability BOMs must have unique artifactIds (for example `numou-identity-bom`, `numou-security-bom`) and must be included in their root reactor. The legacy Identity BOM uses `numou-bom` and is not listed as a root module; it must be corrected before publishing. Tenancy's BOM belongs to the Core reactor and must be aligned with the Core platform BOM without publishing a separate capability BOM.

The shared parent contains build conventions and managed versions only. It does not add capability or infrastructure dependencies to consumer classpaths. The platform BOM aligns published Foundation/platform artifacts. Each group BOM aligns its own artifacts and approved public cross-capability dependencies.

The source branch includes the parent POM, framework aggregator linkage, BOM parent decoupling, and validation/publication workflows. The isolated PR validation has passed (PR #1988, Shared Maven Parent Validation run 7). These artifacts are not considered released until the manual package publication succeeds and a clean consumer build resolves the parent, BOM and Foundation artifacts.

See [Maven Parent and Cross-Repository Extraction Strategy](MAVEN-REPOSITORY-EXTRACTION-STRATEGY.md).


## 13. Subsequent approved capability expansion — Property, Development, Partnership and Project Delivery

**Status:** approved repository portfolio and ownership direction as of 2026-12-27. This section supplements the historical initial extraction wave above. Where the earlier "deferred" list conflicts with this section, this approved expansion is the current direction; historical migration status and acceptance criteria remain valid.

| Repository | Capability group | Primary ownership | Explicit non-ownership |
|---|---|---|---|
| [numou-project](https://github.com/andalus-ai/numou-project) | Project | Industry-neutral project identity/lifecycle, portfolio, WBS where generic, tasks, phases, milestones, dependencies, scheduling, resource assignments and project governance | Construction BOQ/site execution/contracts/certification; property development lifecycle; finance ledger |
| [numou-construction](https://github.com/andalus-ai/numou-construction) | Construction | Construction-specific delivery, construction WBS, BOQ/revisions, quantity surveying, site execution, progress measurement, variations, claims, certification, HSE, QA/QC, consultancy deliverables and handover | Generic project lifecycle, property registry, generic finance, document storage, identity |
| [numou-real-estate](https://github.com/andalus-ai/numou-real-estate) | Real Estate | Property, land parcels, buildings, units, property composition, property-specific lifecycle, interests and authoritative property facts | Generic asset ledger, project lifecycle, construction execution, marketplace, rental agreements, finance, identity and document storage |
| [numou-development](https://github.com/andalus-ai/numou-development) | Development | Development opportunities, feasibility cases/scenarios, development briefs/plans, land assembly coordination, development gates, readiness and delivery/commercialization handoffs | Property registry, generic project scheduling, construction execution, authoritative budgets/ledger, marketplace listings and CRM sales pipeline |
| [numou-partnership](https://github.com/andalus-ai/numou-partnership) | Partnership | Multi-party collaboration relationships, participation/roles, collaboration-specific qualification, arrangements and partnership lifecycle | Canonical Party identity, CRM sales pipeline, marketplace seller/storefront, procurement supplier execution, contract engine, finance ledger and generic workflow engine |
| [numou-syirkah](https://github.com/andalus-ai/numou-syirkah) | Syirkah | Sharia-specific partnership agreement/akad lifecycle, versioned terms and policy references, profit/loss calculation, immutable calculation snapshots, partner capital subledger, distribution entitlements, liability decisions, correction and liquidation | Generic partnership/identity, general-ledger journals, accounting periods, payment execution and external cash rails; these remain with Partnership, Identity and Finance respectively |
| [numou-marketplace](https://github.com/andalus-ai/numou-marketplace) | Marketplace | Commercial seller storefront/listing lifecycle, commercial discovery projections, buyer carts and checkout coordination | Business-formation opportunity publication/applications/participant qualification; canonical product/offering, pricing, inventory, payment/accounting and identity authority |

### 13.1 Cross-capability ownership rules

1. **Project vs Development vs Construction:** Project owns generic project lifecycle; Development owns the business lifecycle and decisions that turn an opportunity into a delivery-ready development; Construction owns construction-specific execution and commercial/technical evidence. These are complementary capabilities, not competing project-management implementations.
2. **Real Estate vs Asset:** Real Estate owns property-specific semantics and relationships. Asset owns generic asset identity/lifecycle and asset accounting semantics where designated. A property may reference a generic Asset record, but neither module may silently duplicate the other's authoritative lifecycle.
3. **Development vs Real Estate:** Development may coordinate land assembly and feasibility using versioned references to Real Estate subjects. It does not become the land/property registry or decide legal title validity.
4. **Development vs Project/Construction:** Development creates a durable, revision-pinned handoff to Project and Construction. Project and Construction own their own aggregates and transitions; no shared tables or assumed cross-service ACID transaction.
5. **Partnership vs CRM/Marketplace/Procurement:** Partnership owns durable collaboration arrangements and participation. CRM owns sales relationships; Marketplace owns marketplace seller/listing and buyer transaction processes; Procurement owns sourcing and purchasing execution. Partner qualification must not duplicate KYC or canonical identity proofing.
6. **Partnership vs Syirkah vs Finance:** Partnership owns generic multi-party participation and collaboration arrangements. Syirkah owns Sharia-specific akad, profit/loss allocation, partner subledger and distribution/liability decisions. Finance owns the general ledger, journal posting and payment execution. Syirkah must use Finance's public contracts and must not create a second general ledger or payment rail.
7. **Marketplace vs Commerce:** Marketplace's repository-specific contract must be reconciled with the broader Commerce ownership matrix. Offering/product, pricing, inventory, payment and accounting authority remain with their canonical owners. Do not create parallel commercial ledgers or silently move order ownership.
8. **Documents and finance:** Document remains the owner of document identity, immutable versions and storage. Finance remains the owner of Money-related financial records, payment execution, accounting and settlement. New industry capabilities store references and source facts, not duplicate documents or financial state.

### 13.2 Neutral governance and Council integration

Council is a neutral governance/review-body concept, not a mandatory repository or a religious policy. A Council is defined by its mandate, scope, membership, quorum, independence, conflict-of-interest controls, decision types, evidence and effective period.

A Sharia Council is an optional specialization/profile selected by an organization or engagement. Other possible profiles include technical, legal, investment, safety or professional review councils. Council opinions/recommendations/approvals are distinct decision channels; they do not automatically substitute for statutory permits, legal opinions, engineering approvals, safety authorization, financial approvals or other competent authorities.

Do not create a standalone Council repository until the cross-capability governance owner and existing Workflow/Policy/Approval contracts have been audited. Domain capabilities may define the review requirement and consume a neutral Council contract, but must not embed universal religious or jurisdictional rules.

### 13.3 Jurisdictional and professional neutrality

- Construction, Real Estate, Development and Partnership must work with conventional/default profiles and without Indonesian-specific or religious configuration.
- Jurisdictional, regulatory, professional and religious rules are optional, versioned profiles with explicit applicability and authority.
- Sharia-compliant consulting is supported as a configured professional/governance profile. Istisna', Syirkah, Murabahah and other contract structures must only be modeled where their actual domain and financial invariants are owned by the appropriate capability and independently reviewed.
- A software workflow records evidence and decisions; it does not certify legal, regulatory, engineering or Sharia validity by itself.
- No development feasibility scenario, valuation, forecast or marketplace match may imply guaranteed investment returns.

### 13.4 Repository and migration status

The existence of these repositories and their initial architecture documents does not establish that source migration, Maven publication, independent builds, adapter integration, database migrations, or production readiness are complete. Apply the migration inventory and acceptance criteria in Sections 6 and 8 to each capability. Do not move or delete source code from Core or sibling repositories without a source-to-target inventory, consumer analysis, migration plan and explicit authorization.


## 14. Finance and Syirkah repository audit — 2026-12-28

The Finance source audit is recorded in [numou-finance: Syirkah and Islamic Finance Ownership Audit](https://github.com/andalus-ai/numou-finance/blob/fix/syirkah-islamic-adapter-dependency/docs/architecture/SYIRKAH-ISLAMIC-FINANCE-OWNERSHIP-AUDIT.md). The repository's Syirkah family already exists inside Finance; do not create a duplicate standalone repository solely to relocate it.

### 14.1 Corrected source-level ownership and dependency evidence

- `numou-accounting-islamic` owns versioned Syirkah agreement terms, policy references and immutable calculation domain artifacts. Its POM depends on Foundation and Accounting Domain.
- `numou-syirkah-domain` currently owns a second Syirkah contract/akad model, partner capital and movement ledger, close snapshots, allocation, correction and liquidation.
- `numou-syirkah-adapter` bridges Islamic Finance business results into the ledger and maps ledger movements to Accounting journal contracts.
- Accounting owns journal posting and financial statements. The Accounting Domain POM does **not** declare a dependency on Islamic Finance in the inspected repository head.
- The concrete dependency defect is the opposite edge: `BusinessResultBridge` imports `SyirkahBusinessResult` from Islamic Finance while the Syirkah adapter POM lacked a direct dependency on `numou-accounting-islamic`. A correction is present on the Finance branch linked above; it is not yet build/test verified.
- The older Accounting integration also contains `SyirkahCloseOperations`, `SyirkahCloseOrchestrator` and V10–V13 Syirkah schema migrations. The inspected `IslamicFinanceResource` serves Sukuk and Zakat only; no dedicated Syirkah REST resource or concrete `SyirkahCloseOperations` adapter was found. `FinancialCloseService` stores close cycles in memory. V10–V13 therefore prove schema presence, not a verified durable Accounting-side Syirkah application. Generic repository/DAO names and runtime wiring still need inspection.

### 14.2 Canonical ownership decision

The existing `numou-syirkah` repository has been bootstrapped with a [capability architecture](https://github.com/andalus-ai/numou-syirkah/blob/docs/syirkah-extraction-baseline/docs/architecture/SYIRKAH-CAPABILITY-ARCHITECTURE.md) and [Finance source migration inventory](https://github.com/andalus-ai/numou-syirkah/blob/docs/syirkah-extraction-baseline/docs/architecture/FINANCE-SOURCE-MIGRATION-INVENTORY.md). This is no longer documentation-only: the target repository now has an initial framework-neutral domain module and application contract/port for approved calculation snapshot application. The first implementation includes tenant/company-scoped deterministic snapshot hashing, exact allocation and currency-scale invariants, approval/policy/hash/scope checks, and JUnit test sources. The Maven reactor and initial domain/application JUnit tests passed in [CI run 52457268001](https://github.com/andalus-ai/numou-syirkah/actions/runs/52457268001). No durable persistence, partner subledger adapter, Finance integration, migration or production readiness is claimed.

1. The target `numou-syirkah` owns approved agreement terms, policy-version references, deterministic profit/loss calculation and immutable calculation snapshots. Its initial `numou-syirkah-domain` and `numou-syirkah-application` modules now define a tenant/company-bound snapshot artifact and application port; the port has no durable implementation yet.
2. Syirkah ledger owns capital/partner movements, applying approved calculations to the ledger, distribution/liability movements, correction and liquidation history. Its stored contract terms may remain as immutable historical evidence during migration, but must not become a second independently mutable agreement authority.
3. Accounting owns journals, ledger posting, fiscal periods and financial statements.
4. Partnership owns generic participation and collaboration arrangements; it does not own the financial ledger.
5. Generic Business Closing owns close orchestration; Finance owns the accounting close and Syirkah-specific financial consequences.

### 14.3 Material integration risk

The current bridge maps `SyirkahBusinessResult` into the ledger's own `FinancialResult` and `ClosePeriod`, but does not pass the Islamic Finance `SyirkahCalculationSnapshot`. The bridge also drops the source result's contract version and evidence reference. The ledger therefore appears to run its own contract/allocation path instead of applying the approved immutable calculation. A deterministic ID does not establish semantic equivalence between two policy calculations. The older Accounting `SyirkahCloseOperations` is only a port in the inspected tree; no concrete implementation was found, and its generic `FinancialCloseService` is in-memory. The older Accounting REST resource named `IslamicFinanceResource` exposes Sukuk and Zakat, not Syirkah.

Before deprecating either model, define a versioned bridge contract that preserves tenant/company, agreement reference/version, policy ID/version, calculation ID/content hash, period, currency/scale, party allocation lines and evidence references. The ledger must reject review-required calculations and must never silently recalculate under a different policy version.

### 14.4 Persistence and verification status

Two separate schema families are present: Syirkah ledger tables under `syirkah_ledger_*` and earlier Accounting tables such as `syirkah_contract`, `syirkah_contract_version`, `syirkah_business_result`, `syirkah_calculation_snapshot` and `syirkah_distribution_obligation`. They have different keys and semantics; no table merge or deletion is authorized by this audit.

The Finance branch corrects stale README statements about JDBC persistence, approvals, historical close correction and the legacy Accounting Syirkah integration; it also corrects the Finance boundary document's inaccurate claim that Accounting Domain depends on Islamic Finance. Maven, PostgreSQL integration tests, CI, artifact publication and runtime authorization have not yet been verified for that branch.

### 14.5 Next steps

1. Keep the target Syirkah Maven reactor and focused domain/application tests enforced in CI for every change; the initial shared-parent install and verification passed in run 52457268001.
2. Verify the Finance branch with reactor/domain-boundary scripts, focused Maven tests and full Maven verify.
3. Trace generic Accounting repository/DAO classes and active consumers of V10–V13 tables.
4. Add bridge tests preserving contract version, policy version, calculation hash and evidence references.
5. Produce tenant/company-aware reconciliation between the two persistence families.
6. Only then propose compatibility migration and staged deprecation of duplicate agreement/calculation state.
7. Keep Sharia interpretations versioned, effective-dated and reviewer-approved; the current rule catalog is an implementation trace, not a universal ruling.
## 14. Approved capability expansion — Venture

**Status:** Initial ownership baseline approved for architecture planning; implementation and source migration are not yet verified.

| Repository | Capability group | Primary ownership | Explicit non-ownership |
|---|---|---|---|
| [numou-venture](https://github.com/andalus-ai/numou-venture) | Venture | Neutral business-undertaking identity, purpose, scope, structure, lifecycle, venture relationships, and durable completion/dissolution history | Canonical party identity; partnership relationships/roles; opportunity and deal negotiation; contract execution; project delivery; asset lifecycle; Finance/Money/accounting/settlement; Sharia-specific Syirkah rules; tenant lifecycle; BOS workspace provisioning; workflow engine; shared audit/history |

### 14.1 Venture boundary rules

1. **Venture vs Organization:** Organization/Party owns canonical identity. Venture represents an undertaking and does not imply incorporation or a separate legal entity.
2. **Venture vs Partnership:** Partnership owns collaboration relationships, participation, qualifications and collaboration arrangements. A venture may reference multiple partnerships; a partnership may participate in multiple ventures.
3. **Venture vs Deal:** Deal owns opportunity-to-agreement negotiation and due diligence. Venture accepts an idempotent, revision-pinned formation handoff and owns the resulting undertaking lifecycle.
4. **Venture vs Contract:** Contract owns binding agreements and obligations. A venture may be governed by multiple contracts over time.
5. **Venture vs Project:** Venture owns the business undertaking; Project owns delivery execution, WBS, tasks, milestones and scheduling.
6. **Venture vs Syirkah:** Syirkah owns Sharia-specific contractual/economic arrangements and profit/loss allocation. Venture remains neutral and may reference Syirkah arrangements without requiring them.
7. **Venture vs BOS:** BOS owns workspace composition, module activation and provisioning. A venture may have zero or more workspaces; workspace creation alone does not activate a venture.
8. **Venture vs Finance/Business Closing:** Finance owns financial records and settlement execution; Business Closing owns generic financial-period closing where established. Venture records lifecycle decisions and references to closing outcomes, not balances or allocations.
9. Portfolio ownership must be audited against Project and Investment capabilities before adding a Venture-owned portfolio aggregate.
10. Completed or dissolved ventures remain historically addressable subject to privacy, retention, legal-hold and shared-record policies. Archival is not deletion.

### 14.2 Integration and neutrality

- Deal formation handoff must be tenant-scoped, actor-authorized, idempotent and pinned to the accepted source revision.
- Sibling aggregates are referenced through stable public contracts; no shared persistence entities or tables.
- Religious, jurisdictional, regulatory and industry policies remain optional, versioned and explicitly applicable.
- Venture status does not certify profitability, investment suitability, solvency, legal validity, regulatory compliance or Sharia compliance.
- The repository's initial architecture baseline does not establish implementation, source migration, Maven publication, adapter integration or production readiness.

## Analytics capability ownership

| Capability | Canonical repository | Ownership | Explicit non-ownership |
|---|---|---|---|
| Analytics | [numou-analytic](https://github.com/andalus-ai/numou-analytic) | Tenant-governed ingestion, analytical transformations/projections, metric execution infrastructure, governed queries, reports, dashboards, data quality, lineage and derived insights | Operational source records and transactions, source-domain metric meaning/formulas, event transport, audit/history retention, tenant lifecycle, authorization policy, accounting/financial postings, AI agent/model orchestration and chart/UI rendering |

Source capabilities remain authoritative for their business facts and metric semantics. Analytics consumes approved public contracts/events/exports and must not read private persistence models or mutate source operational state. Numou Events owns event delivery; Numou History owns historical/audit records; Core owns canonical Tenancy; Security owns authorization policy. Alhambra and Tenun provide presentation and chart rendering, not analytical computation. Catalog status records the repository's current maturity and must not be interpreted as implementation readiness.

## Approved capability expansion — Preneur

**Status:** Initial ownership baseline approved; the first professional-profile domain slice is present on an open draft PR, while build/CI and consumer integration remain unverified.

| Repository | Capability group | Primary ownership | Explicit non-ownership |
|---|---|---|---|
| [numou-preneur](https://github.com/andalus-ai/numou-preneur) | Preneur | Professional and entrepreneurial profile lifecycle; career/experience claims; skills and expertise; entrepreneur, investor and advisor profile extensions; professional portfolio references; collaboration preferences; provenance and evidence-backed professional assertions | Canonical person/organization identity; authentication and authorization; tenant lifecycle; social graph/feed/messaging; opportunity listings; deal negotiation; partnership contracts; venture lifecycle; employment/payroll; financial commitments; credential proofing and document storage |

### Preneur boundary rules

1. Identity remains authoritative for canonical person and organization subjects. Preneur stores references and owns only professional-domain profile data.
2. Professional roles are descriptive profile classifications. They do not grant access, establish employment, confer legal capacity, appoint a partner, qualify an investor or create a contractual commitment.
3. Investor interest and declared capacity are claims, not investment offers, proof of funds, suitability determinations, regulatory eligibility or commitments.
4. Partnership owns actual partner relationships and participation; Workforce owns employment; Deal owns negotiation; Venture owns the undertaking lifecycle; Opportunity owns opportunity listings and applications.
5. Security and qualified issuers own authentication and proofing. Preneur may retain typed verification outcomes and references to evidence, but must not implement identity proofing or duplicate credentials.
6. Social owns connections, feeds and messaging. Preneur publishes privacy-aware professional projections; it does not own the social graph.
7. Profile visibility is a presentation preference, never an authorization check. Discovery projections must honor consent, tenant scope, source permissions and retention/deletion policy.
8. Entrepreneur, investor and advisor are composable professional profile extensions, not mutually exclusive account types.
9. Religious, jurisdictional, regulatory and industry policies remain optional and versioned. Preneur is neutral by default.
10. Repository existence and an open draft PR do not establish successful builds, publication, production readiness, source migration or consumer adoption.


## Approved capability expansion — Opportunity

**Status:** Initial ownership baseline accepted; documentation-only repository foundation. Implementation, source migration, builds and consumer integration remain unverified.

| Repository | Capability group | Primary ownership | Explicit non-ownership |
|---|---|---|---|
| [numou-opportunity](https://github.com/andalus-ai/numou-opportunity) | Opportunity | Neutral business-formation opportunity identity and lifecycle; opportunity briefs, requirements, eligibility, publication, expressions of interest, applications, invitations, evaluation, selection and explicit downstream handoffs | Customer/CRM leads and sales opportunities; commercial offerings, seller listings, storefronts, carts and checkout; professional profiles; deal negotiation; partnership relationships; venture lifecycle; contracts, financial commitments and project execution |

### Opportunity boundary rules

1. **Opportunity vs Customer/CRM:** Customer/CRM owns customer lifecycle, leads, sales pipeline and sales opportunities. Opportunity owns openings to form or expand a business undertaking by finding investors, founders, operating partners, advisors, specialists, suppliers, customers or other contributors. A CRM-to-Opportunity referral requires an explicit provenance-preserving handoff; aggregates are not shared.
2. **Opportunity vs Marketplace:** Marketplace owns commercial seller listings, storefront presentation, discovery projections, carts and checkout coordination. Opportunity owns business-formation briefs, eligibility, applications and participant selection. A product/service listing may be referenced, but checkout is never an Opportunity application.
3. **Opportunity vs Preneur:** Preneur owns professional, entrepreneurial, investor and advisor profiles and evidence-backed profile claims. Opportunity references authorized profile projections; a profile classification does not create an application, commitment or authority.
4. **Opportunity vs Deal:** Opportunity owns discovery and qualification before deal formation. Deal owns proposals, negotiation, due diligence and formation. Conversion is explicit, idempotent and pinned to an Opportunity revision.
5. Opportunity search semantics remain domain-owned. Do not reuse Marketplace's commercial listing aggregate or make Marketplace a runtime dependency merely to reuse its current search adapter. Shared search infrastructure requires a separately approved neutral owner.
6. Religious, jurisdictional, regulatory and industry policies remain optional, versioned and explicitly applicable. Opportunity is neutral by default and does not decide Sharia validity or investment suitability.
7. Opportunity records and decisions remain historically addressable subject to privacy, retention, legal-hold and deletion/anonymization policies. Archival is not deletion.

## Approved capability expansion — Governance

**Status:** Initial ownership baseline and M1 domain/application foundation in progress. Persistence, API, event delivery, production authorization integration and consumer migration remain unverified.

| Repository | Capability group | Primary ownership | Explicit non-ownership |
|---|---|---|---|
| [numou-governance](https://github.com/andalus-ai/numou-governance) | Shared business | Governance frameworks and bodies; mandates, appointments and authority assignments; governance cases and deliberation; conflicts/recusals; quorum/voting; decisions, resolutions, oversight and remediation | Canonical identity and organization structure; authentication and access authorization; workflow execution; contract engine; document storage; generic audit/history platform; Sharia methodology; ledger, payment execution and operational command execution |

### Governance boundary rules

1. Governance business authority is distinct from Security access authorization. A permitted application action does not prove the actor holds a mandate to make the business decision.
2. Gamelan owns workflow definitions and execution, retries, deadlines and recovery. Governance defines the decision authority and records/evaluates governance outcomes.
3. Identity and Organization remain canonical for people, organizations, units and membership. Governance stores references and effective-dated appointments.
4. Document owns document identity, immutable versions and storage. Governance stores evidence references pinned to the reviewed version.
5. History owns historical knowledge/provenance and Security owns security audit. Governance records decision provenance but does not create a generic audit platform.
6. Sharia owns methodology and policy. A Sharia Council is an optional governance-body profile; council opinions, recommendations, approvals and binding resolutions remain distinct outcomes.
7. A resolution does not execute a payment, journal posting, contract obligation or operational command. The downstream capability remains authoritative for execution and outcome.
8. Delegated authority must never exceed the delegator's effective scope, outcomes, limits or validity. Delegation remains unavailable until the complete chain can be validated.
9. Tenant and actor context must be trusted; tenant scope is mandatory on repository queries and persistence constraints.
10. Repository existence and initial domain/application contracts do not establish persistence, API, publication, consumer migration or production readiness.

