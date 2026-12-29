# Syirkah Ecosystem Capability Baseline

**Status:** Proposed target architecture; repository existence and implementation maturity are recorded separately.  
**Scope:** Syirkah Preneur and Syirkah.com / BOSS, backed by neutral Numou capabilities.

## 1. Architectural intent

Syirkah Preneur is the business-network and deal-formation experience. Syirkah.com / BOSS is the configurable Business Operating System used to operate ventures and other organizations. Numou owns reusable business invariants and public contracts; product repositories own product orchestration, UX, packaging and deployment composition. Numou remains neutral by default. Sharia-specific behavior is provided by dedicated capabilities, policy profiles and extensions, not imposed on unrelated consumers. Alhambra is the shared UI foundation.

A capability repository is not automatically a microservice, Maven artifact, database or deployment unit. Modular-monolith and distributed deployments must reuse the same capability contracts.

## 2. Product-to-capability map

### 2.1 Syirkah Preneur

| Capability | Intended canonical owner | Product responsibility |
|---|---|---|
| Venture | [numou-venture](https://github.com/andalus-ai/numou-venture) | Neutral business undertaking identity, lifecycle, portfolio and completion |
| Social | [numou-social](https://github.com/andalus-ai/numou-social) | Social graph, publishing interactions, communities and engagement |
| Preneur | [numou-preneur](https://github.com/andalus-ai/numou-preneur) | Professional, entrepreneur, investor and advisor profiles, experience and interests |
| Opportunity | [numou-opportunity](https://github.com/andalus-ai/numou-opportunity) | Opportunity listing, eligibility, expressions of interest and applications |
| Deal | [numou-deal](https://github.com/andalus-ai/numou-deal) | Deal room, proposals, negotiation, due diligence and deal progression |
| Governance | [numou-governance](https://github.com/andalus-ai/numou-governance) | Reusable decisions, delegation, approvals and policy governance |

Identity remains the canonical owner of people and organization identity. Preneur must not become a second identity registry. Social owns reusable social interaction semantics; Preneur owns professional/business profile semantics. Opportunity owns opportunity lifecycle; Deal owns negotiation and deal formation. A finalized deal may request venture creation through Venture's public application contract.

### 2.2 Syirkah.com / BOSS

| Capability | Intended canonical owner | Product responsibility |
|---|---|---|
| BOSS composition | [numou-bos](https://github.com/andalus-ai/numou-bos) | Capability catalog consumption, suite composition, dependency resolution, tenant provisioning, activation, configuration and lifecycle |
| Partnership | [numou-partnership](https://github.com/andalus-ai/numou-partnership) | Generic multi-party relationships, participation, contextual roles and collaboration lifecycle |
| Contract | Contract capability; repository decision pending audit | Agreement lifecycle, obligations, amendments, execution and termination |
| Finance | [numou-finance](https://github.com/andalus-ai/numou-finance) | Money-related invariants, accounting, ledger, payment execution, billing, AR/AP and settlement |
| Accounting—Sharia extension | Initially within Finance pending source/contract audit | Sharia-specific accounting policies, treatments and reporting extensions; do not fork the accounting engine |
| Business Closing | [numou-business-closing](https://github.com/andalus-ai/numou-business-closing) | Generic period close orchestration, reconciliation coordination, performance snapshots, approval and controlled reopening |
| Syirkah | [numou-syirkah](https://github.com/andalus-ai/numou-syirkah) | Sharia partnership arrangements, contributions, contractual allocation, partner entitlements and settlement decisions |
| Workforce | [numou-workforce](https://github.com/andalus-ai/numou-workforce) | Worker/employee lifecycle and workforce operations |
| Commerce | [numou-commerce](https://github.com/andalus-ai/numou-commerce) | Product, offer, sales, order, POS and commercial lifecycle |
| Project | [numou-project](https://github.com/andalus-ai/numou-project) | Generic project and portfolio execution |
| Asset | [numou-asset](https://github.com/andalus-ai/numou-asset) | Generic asset identity and lifecycle |
| Governance | [numou-governance](https://github.com/andalus-ai/numou-governance) | Decisions, delegated authority, controls and governance workflows |
| Sharia | [numou-sharia](https://github.com/andalus-ai/numou-sharia) | Versioned Sharia policy profiles, applicability, review, findings and remediation |
| Analytics | [numou-analytic](https://github.com/andalus-ai/numou-analytic) | Operational, financial, venture and portfolio analytics |
| Subscription | Existing Finance-owned subscription capability; verify current module location | Subscription lifecycle, plans, renewals and entitlements |
| Billing | Finance-owned unless audit proves a distinct reusable boundary | Invoices, receivables/payables and billing execution; avoid duplicate Finance ownership |

BOSS is a composition and provisioning capability, not a replacement for Numou's application platform or tenant lifecycle. It consumes platform capability descriptors and provisioning contracts; it does not duplicate Core Tenancy.

## 3. Critical domain distinctions

These concepts are related but not interchangeable:

- **Identity / Party:** who a person or organization is.
- **Preneur profile:** professional and entrepreneurial representation.
- **Partnership:** relationship and collaboration among parties.
- **Venture:** a business undertaking with its own lifecycle.
- **Opportunity:** a proposed or discoverable business possibility.
- **Deal:** negotiation and formation around a potential arrangement.
- **Contract:** binding agreement and obligations.
- **Syirkah:** Sharia-specific partnership arrangement and economic rules.
- **Project:** bounded body of work used to deliver an outcome.
- **BOSS workspace:** operational composition of capabilities for a tenant/business context.

A venture may have multiple partnerships, contracts, projects and operational workspaces over time. A partnership may exist without a venture. Not every venture is a Syirkah. A deal is not itself a contract, and contract execution does not automatically provision a venture.

## 4. Financial closing versus Syirkah allocation

Keep generic business closing separate from Sharia-specific allocation.

**Business Closing owns:** closing calendars and periods; cut-off coordination; reconciliation status; collection of approved source facts and accounting references; closing checklists and approvals; versioned performance snapshots; controlled reopening and correction history.

**Syirkah owns:** contractual profit/loss allocation; nisbah and entitlement interpretation under the applicable agreement; partner capital and other contribution treatment; retained profit and reinvestment decisions where contractually relevant; partner entitlement statements and distribution decisions; partner exit and final Syirkah settlement rules.

**Finance owns:** chart of accounts, journals, ledger integrity and financial periods; financial recognition and accounting policy; payment execution, invoices, receivables/payables and settlement execution; posting approved allocation and settlement effects through public Finance contracts.

A closing snapshot identifies the agreement revision, policy versions, source-data cut-off, calculation version, approvals and resulting financial references. Closed results must not be silently rewritten. Corrections use explicit adjustments or controlled reopening.

A closing period does not guarantee distributable profit or payment. Losses, retained results, unresolved receivables, liquidity constraints and legal holds remain representable.

## 5. Contextual roles and economic relationships

A person may be an investor in one agreement, a managing partner in another, and an employee or service provider in a third. These are contextual relationships, not mutually exclusive global user roles.

Keep separate: partner participation and contractual rights; management authority and delegation; employment/worker engagement and Ajir compensation; separately contracted service or Wakalah compensation; expense reimbursement; profit entitlement and actual distribution.

Do not infer that a managing partner is an employee or that management activity automatically creates a salary entitlement. Equally, do not prohibit a separately valid employment/service arrangement where the agreement and applicable policy permit it. Record the contractual basis and accounting treatment explicitly.

## 6. Sharia policy architecture

Numou Sharia is a cross-domain policy and review capability, not a second accounting, contract or Syirkah engine.

It should support versioned policy profiles and effective dates; jurisdiction/scholarly methodology references where configured; applicability assessments and rationale; qualified human review and approval; non-compliance findings, remediation and evidence; and audit trails for policy version and decision provenance.

Numou Syirkah owns Syirkah domain invariants. Finance owns accounting invariants. A Sharia accounting extension consumes Finance contracts and applicable Sharia policy contracts. Do not hardcode one interpretation as a universal platform assumption. The supplied Panduan Syirkah Lengkap is a domain reference input, not the sole authority for all rulings; policy profiles and qualified review are required.

## 7. Repository status and creation decisions

Repository existence is evidence only of a GitHub repository. It is not evidence of implementation, migration, buildability, publication or production readiness.

Repositories observed during this baseline:
- numou-venture, numou-bos, numou-syirkah, numou-preneur, numou-opportunity, numou-deal, numou-governance, numou-business-closing and numou-sharia exist as empty repositories at inspection time.
- numou-social, numou-analytic, numou-workforce and numou-commerce already contain repository content and must be audited before scaffolding or ownership changes.
- numou-partnership, numou-finance, numou-project and numou-asset are existing capability owners and must be reused/extended rather than duplicated.
- A dedicated numou-contract, numou-accounting-sharia and numou-billing repository was not found. Do not create these automatically: audit current ownership and code first. Sharia accounting should initially be an extension of Finance; Billing remains Finance-owned unless a genuine independent boundary is demonstrated.
- Subscription is already associated with Finance ownership; verify its current module path before planning extraction.

Catalog registration must accurately reflect each repository's observed state. Do not mark an empty repository as implemented or migrated.

## 8. Dependency and integration rules

1. Product repositories orchestrate capabilities; they do not import private persistence entities or write another capability's tables.
2. Cross-capability interactions use documented public application contracts or versioned API/event contracts.
3. Avoid compile-time dependency cycles. Use application ports, events and composition adapters where collaboration is bidirectional.
4. Events/commands carry tenant, actor, correlation/causation, aggregate revision, schema version and idempotency identity where relevant.
5. Financial side effects use Finance contracts, explicit source references, durable idempotency and reliable outbox/inbox delivery.
6. Authorization is evaluated for actor, tenant, action and resource; workspace membership or a capability manifest is not authorization.
7. Historical business records remain traceable after a venture completes. Archival and deletion requests respect shared ownership, legal retention, dispute holds and privacy requirements.
8. SaaS and on-premise are deployment profiles over the same capability contracts. Do not fork business rules by deployment topology.
9. Use Alhambra for the shared UI foundation; avoid domain-specific UI wrappers where canonical neutral components suffice.

## 9. Implementation and migration gates

For each repository:
1. Inspect the live recursive tree, README, AGENTS, Maven reactor, source, tests, migrations, CI and release metadata.
2. Inventory source paths, artifact coordinates, consumers, API/event contracts, persistence and tenant/security semantics.
3. Define ownership, non-ownership, aggregate boundaries, public contracts and dependency direction.
4. Establish a minimal domain/application foundation with invariant tests before infrastructure adapters.
5. Verify clean-checkout build and tests using actual documented commands.
6. Verify independent artifact publication and consumer resolution before decommissioning source modules.
7. Update the Numou catalog and ownership matrix with evidence, not assumptions.

## 10. Recommended execution sequence

1. Reconcile this baseline with the normative Domain Capability Matrix and capability catalog.
2. Audit existing numou-social, numou-analytic, numou-workforce, numou-commerce, numou-partnership and numou-finance before changing ownership or creating duplicate modules.
3. Establish numou-venture domain/application contracts.
4. Establish numou-bos capability descriptors, suite manifests, dependency resolution and provisioning boundaries, consuming Core platform contracts.
5. Establish numou-syirkah after tracing and separating the current Finance Syirkah implementation.
6. Establish generic numou-business-closing only after proving closing invariants are reusable beyond Syirkah and do not duplicate Finance accounting close.
7. Audit and establish Opportunity, Deal, Preneur and Governance boundaries.
8. Establish Sharia policy contracts and integrate them with Syirkah and Finance.
9. Implement Preneur and BOSS product orchestration after backend contracts are stable.

Do not create speculative Maven artifacts for every row at once. Start with domain/application contracts, tests and explicit dependency evidence; add adapters and artifacts as real consumers require them.
