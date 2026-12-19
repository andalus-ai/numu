# Numou

Numou is a modular business platform organized around reusable business capabilities. Capabilities own business invariants and explicit contracts; applications compose them for their deployment and industry needs.

## Architecture principles

- **Capability-first boundaries:** each capability owns a coherent domain and publishes intentional contracts.
- **Neutral core, domain extensions:** keep reusable concepts industry-agnostic; put specialized semantics in extensions and adapters.
- **Explicit dependencies:** consume public contracts rather than another capability's persistence model or private implementation.
- **Deployment-neutral business rules:** the same rules should work in a standalone application, modular monolith, or distributed deployment.
- **Verifiable boundaries:** use tests, architecture checks, and CI to detect accidental coupling.

These principles describe the intended architecture. Existing modules may still be migrating toward it.

## Start here

- [Contributor and AI agent instructions](AGENTS.md)
- [Numou vs HashMicro — Competitive Audit M0 baseline](docs/architecture/NUMOU-HASHMICRO-COMPETITIVE-AUDIT-M0.md)
- [ADR-003: Reusable capability modules across deployment topologies](docs/architecture/ADR-003-reusable-capability-modules.md)
- [Domain capability ownership matrix](docs/architecture/DOMAIN-CAPABILITY-MATRIX.md)
- [Core ownership and repository structure](docs/architecture/CORE-OWNERSHIP-AND-STRUCTURE.md)
- [Core module inventory — M0](docs/architecture/CORE-MODULE-INVENTORY.md)
- [Core dependency matrix — M0](docs/architecture/CORE-DEPENDENCY-MATRIX.md)
- [Core Maven reactor topology and dependency audit](docs/architecture/CORE-MAVEN-DEPENDENCY-GRAPH.md)
- [Maven BOM ownership and composition](docs/architecture/MAVEN-BOM-OWNERSHIP.md)
- [Numou Application Platform — M1 foundation and capability architecture audit](docs/architecture/NUMOU-APPLICATION-PLATFORM-M1-FOUNDATION.md)
- [Numou Application Platform — M2 descriptor and Gamelan workflow contract](docs/architecture/NUMOU-APPLICATION-PLATFORM-M2-DESCRIPTOR-GAMELAN-CONTRACT.md)
- [Numou Application Platform — M3 manifest validator and capability resolver](docs/architecture/NUMOU-APPLICATION-PLATFORM-M3-VALIDATOR-RESOLVER.md)
- [Numou Application Platform — M4 tenant installation lifecycle](docs/architecture/NUMOU-APPLICATION-PLATFORM-M4-TENANT-INSTALLATION.md)
- [Numou Application Platform — M5 PostgreSQL installation store and outbox](docs/architecture/NUMOU-APPLICATION-PLATFORM-M5-POSTGRES-OUTBOX.md)
- [Numou Application Platform — M6 installation provisioning worker](docs/architecture/NUMOU-APPLICATION-PLATFORM-M6-PROVISIONING-WORKER.md)
- [Numou Application Platform — M7 terminal failure reconciliation](docs/architecture/NUMOU-APPLICATION-PLATFORM-M7-TERMINAL-FAILURE-RECONCILIATION.md)
- [Numou Application Platform — M8 operator operations and audited redrive](docs/architecture/NUMOU-APPLICATION-PLATFORM-M8-OPERATOR-OPERATIONS-REDRIVE.md)
- [Unified Error Contract and Capability Catalog Architecture](docs/architecture/UNIFIED-ERROR-CONTRACT.md)
- [Architecture decisions and plans](docs/architecture/)

This repository contains multiple Maven reactor roots; do not assume a single root-level pom.xml. Use the relevant module's documented reactor and the repository CI workflow when building or testing changes.

## Repository and capability ownership

**andalus-ai/numu is Numou Core.** It owns the shared framework/Foundation and the canonical Tenancy implementation. It is not the active source repository for every business capability.

The initial extraction portfolio is the Core Platform plus the nine capability repositories below. The [Domain Capability Matrix](docs/architecture/DOMAIN-CAPABILITY-MATRIX.md) is normative for ownership and migration status; a repository's existence or a staged source copy does not mean that migration has been accepted.

| Repository | Capability | Ownership |
|---|---|---|
| [numu](https://github.com/andalus-ai/numu) | Core + Tenancy + Application Platform | Shared framework, Foundation, tenant lifecycle/context, optional application installation and composition control plane |
| [numou-identity](https://github.com/andalus-ai/numou-identity) | Identity | Canonical person, organization, party, principal references, profiles, contact points and addresses |
| [numou-security](https://github.com/andalus-ai/numou-security) | Security | Authentication, credentials, sessions, authorization, policy, roles/permissions and security audit |
| [numou-finance](https://github.com/andalus-ai/numou-finance) | Finance | Money-related business invariants, accounting, ledger, payment, wallet, billing, AR/AP, settlement and Syirkah finance |
| [numou-commerce](https://github.com/andalus-ai/numou-commerce) | Commerce | Product/catalog, offers, pricing, promotion, cart, checkout, orders, POS, merchant and marketplace lifecycle |
| [numou-customer](https://github.com/andalus-ai/numou-customer) | Customer | Customer lifecycle, CRM, leads, opportunities, interactions, consent, loyalty and customer projections |
| [numou-supply-chain](https://github.com/andalus-ai/numou-supply-chain) | Supply Chain | Inventory, warehouse, procurement, purchasing, receiving, fulfillment, manufacturing and quality |
| [numou-logistics](https://github.com/andalus-ai/numou-logistics) | Logistics | Shipment, parcel, cargo, courier, consignment, dispatch, delivery, tracking, custody and proof of delivery |
| [numou-mobility](https://github.com/andalus-ai/numou-mobility) | Mobility | Driver/fleet operations, vehicles, trips/rides, dispatch, fare policy and mobility-specific location behavior |
| [numou-workforce](https://github.com/andalus-ai/numou-workforce) | Workforce | Employee/worker lifecycle, workforce profile, attendance, shifts, leave, scheduling, skills, recruitment and performance |
| [numou-advertising](https://github.com/andalus-ai/numou-advertising) | Advertising |  module |
| [numou-asset](https://github.com/andalus-ai/numou-asset) | Asset |  module |
| [numou-automotive](https://github.com/andalus-ai/numou-automotive) | Automotive |  module |
| [numou-budget](https://github.com/andalus-ai/numou-budget) |  module |
|  [numou-commerce](https://github.com/andalus-ai/numou-commerce) |  Commerce | module |
|  [numou-construction](https://github.com/andalus-ai/numou-construction) | Construction | module |
| [numou-content](https://github.com/andalus-ai/numou-content) | Content |  module |
| [numou-corporate](https://github.com/andalus-ai/numou-corporate) | Corporate | Corporate module |
| [numou-crm](https://github.com/andalus-ai/numou-crm) | Customer Relationship Management | Customer Relationship Management module |
| [numou-developer-platform](https://github.com/andalus-ai/numou-developer) | Developer Platform |  module |
| [numou-document](https://github.com/andalus-ai/numou-document) | Document management | Document management module |
| [numou-education](https://github.com/andalus-ai/numou-education) | Education | Education module |
|  [numou-events](https://github.com/andalus-ai/numou-events) | Events |Events module |
|  [numou-feedback](https://github.com/andalus-ai/numou-feedback) | Feedback |Feedback module |
| [numou-fnb](https://github.com/andalus-ai/numou-fnb) | Food and Beverage | Food and Beverage module |
| [numou-geo](https://github.com/andalus-ai/numou-geo) | Geo | Geo module |
|  [numou-history](https://github.com/andalus-ai/numou-history) | History | History module |
| [numou-it](https://github.com/andalus-ai/numou-it) | IT | IT module |
| [numou-leaderboard](https://github.com/andalus-ai/numou-leaderboard) | Leaderboard | Leaderboard module |
| [numou-notification](https://github.com/andalus-ai/numou-notification) | Notification | Notification module |
|  [numou-organization](https://github.com/andalus-ai/numou-organization) | Organization | Organization module |
|  [numou-product](https://github.com/andalus-ai/numou-product) | Product |Product module |
| [numou-project](https://github.com/andalus-ai/numou-project) | Project | Project module |
| [numou-queue](https://github.com/andalus-ai/numou-queue) | Queue | Queue module |
| [numou-reservation](https://github.com/andalus-ai/numou-reservation) | Reservation | Reservation module |
|  [numou-social](https://github.com/andalus-ai/numou-social) | Social | Social module |
|  [](https://github.com/andalus-ai/numou-supply-chain | Supply Chain | Supply Chain module |
| Support | ](https:/github.com/andalus-ai/numou-support | Support module |
| Survey | ](https:/github.com/andalus-ai/numou-survey | Survey module |

| Workspace | ](https:/github.com/andalus-ai/numou-workspace | Workspace module |


|Hospitality  [Hospitality](https://github.com/andalus-ai/numou-hospitality) |





### Migration status and repository hygiene

- The nine capability repositories are the target ownership portfolio, not an assertion that all nine migrations are complete. Follow the migration evidence and status in the [Domain Capability Matrix](docs/architecture/DOMAIN-CAPABILITY-MATRIX.md).
- `core/tenancy/` is the canonical in-repository source path for Core Tenancy and is included by `core/pom.xml`; `numou-tenancy` is a historical/staged copy only. Do not develop or publish a competing Tenancy implementation there.
- Security has a staged transfer, but it is not accepted until its independent clean build, security tests, publication and consumer migration are verified.
- Identity extraction remains pending according to the matrix. Do not remove its source from Core until the destination and consumers pass the migration criteria.
- budget/ is currently inventoried as a Finance source root; product/ as a Commerce source root. Their standalone repository names must not create competing ownership for those invariants.
- Logistics, Mobility and Workforce source roots contain boundaries that require the splits documented in the matrix (notably fleet vs shipment, and scheduled passenger transport vs parcel transport).

### Deferred and later-wave capabilities

The following areas remain in Core/the monorepo or are subject to a later repository decision. Their presence in the wider Andalus/Numou GitHub organization does not make them part of the initial extraction wave or authorize moving their source in this consolidation:

- Advertising, content/CMS, documents and storage;
- Asset management, automotive, automotive parts and vehicle service;
- Budget and Product as source roots owned by Finance and Commerce respectively (not separate competing capability owners);
- Construction, hospitality, restaurant/F&B, education, events, attendee and other industry extensions;
- Corporate governance, geo primitives and history/timeline;
- Developer platform and Iket integration;
- Feedback and survey;
- IT, queue management and reservation;
- Leaderboard and social graph;
- Notification and communication;
- Project, workspace and knowledge management;
- Support/ticketing (subject to the Customer/Support ownership decision in the matrix);
- AI, agents, MCP and analytics (Application Platform is Core-owned but remains an optional, separately built platform capability).

Do not delete, relocate or turn these areas into new cross-repository dependencies as part of a documentation alignment change. Update the matrix and obtain an explicit ownership decision before a later extraction wave.

## Contributing

Before changing code, inspect the owning capability's existing contract, implementation, tests, migrations, build metadata and consumers. Follow [AGENTS.md](AGENTS.md) for dependency boundaries, test expectations and AI-agent safeguards. For architectural changes, explain the ownership decision and update the relevant architecture documentation.
