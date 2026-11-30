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
- [Numou Application Platform — M1 foundation and capability architecture audit](docs/architecture/NUMOU-APPLICATION-PLATFORM-M1-FOUNDATION.md)
- [Numou Application Platform — M2 descriptor and Gamelan workflow contract](docs/architecture/NUMOU-APPLICATION-PLATFORM-M2-DESCRIPTOR-GAMELAN-CONTRACT.md)
- [Numou Application Platform — M3 manifest validator and capability resolver](docs/architecture/NUMOU-APPLICATION-PLATFORM-M3-VALIDATOR-RESOLVER.md)
- [Numou Application Platform — M4 tenant installation lifecycle](docs/architecture/NUMOU-APPLICATION-PLATFORM-M4-TENANT-INSTALLATION.md)
- [Numou Application Platform — M5 PostgreSQL installation store and outbox](docs/architecture/NUMOU-APPLICATION-PLATFORM-M5-POSTGRES-OUTBOX.md)
- [Numou Application Platform — M6 installation provisioning worker](docs/architecture/NUMOU-APPLICATION-PLATFORM-M6-PROVISIONING-WORKER.md)
- [Numou Application Platform — M7 terminal failure reconciliation](docs/architecture/NUMOU-APPLICATION-PLATFORM-M7-TERMINAL-FAILURE-RECONCILIATION.md)
- [Numou Application Platform — M8 operator operations and audited redrive](docs/architecture/NUMOU-APPLICATION-PLATFORM-M8-OPERATOR-OPERATIONS-REDRIVE.md)
- [Architecture decisions and plans](docs/architecture/)

This repository contains multiple Maven reactor roots; do not assume a single root-level `pom.xml`. Use the relevant module's documented reactor and the repository CI workflow when building or testing changes.


## Numou Domain Capability

| Name | Repo | Description |
|------|------|-------------|
| Core | github.com/andalus-ai/numou | Numou Core module: platform API, tenant installation, etc.  |
| Finance | github.com/andalus-ai/numou | Finance module |
| Advertising | github.com/andalus-ai/numou-advertising | Advertising module |
| Asset | github.com/andalus-ai/numou-asset |  module |
| Automotive | github.com/andalus-ai/numou-automotive |  module |
| Budget | github.com/andalus-ai/numou-budget |  module |
| Commerce | github.com/andalus-ai/numou-commerce |  module |
| Construction | github.com/andalus-ai/numou-construction |  module |
| Content | github.com/andalus-ai/numou-content | Content management module |
| Corporate | github.com/andalus-ai/numou-corporate | Corporate module |
| CRM | github.com/andalus-ai/numou-crm | Customer Relationship Management module |
| Developer Platform | github.com/andalus-ai/numou-developer-platform |  module |
| Document | github.com/andalus-ai/numou-document | Document management module |
| Education | github.com/andalus-ai/numou-education | Education module |
| Events | github.com/andalus-ai/numou-events | Events module |
| Feedback | github.com/andalus-ai/numou-feedback | Feedback module |
| Finance | github.com/andalus-ai/numou-finance | Finance module |
| F&B | github.com/andalus-ai/numou-fnb | Food and Beverage module |
| Geo | github.com/andalus-ai/numou-geo | Geo module |
| History | github.com/andalus-ai/numou-history | History module |
| Identity | github.com/andalus-ai/numou-identity | Identity module |
| IT | github.com/andalus-ai/numou-it | IT module |
| Leaderboard | github.com/andalus-ai/numou-leaderboard | Leaderboard module |
| Logistics | github.com/andalus-ai/numou-logistics | Logistics module |
| Mobility | github.com/andalus-ai/numou-mobility | Mobility module |
| Notification | github.com/andalus-ai/numou-notification |  module |
| Organization | github.com/andalus-ai/numou-organization | Organization module |
| Product | github.com/andalus-ai/numou-product | Product module |
| Project | github.com/andalus-ai/numou-project | Project module |
| Queue | github.com/andalus-ai/numou-queue | Queue module |
| Reservation | github.com/andalus-ai/numou-reservation | Reservation module |
| Security | github.com/andalus-ai/numou-security | Security module |
| Social | github.com/andalus-ai/numou-social | Social module |
| Supply Chain | github.com/andalus-ai/numou-supply-chain | Supply Chain module |
| Support | github.com/andalus-ai/numou-support | Support module |
| Survey | github.com/andalus-ai/numou-survey | Survey module |
| Workforce | github.com/andalus-ai/numou-workforce | Workforce module |
| Workspace | github.com/andalus-ai/numou-workspace | Workspace module |

## Contributing

Before changing a capability, inspect its existing contract, implementation, tests, and related architecture documents. Follow [AGENTS.md](AGENTS.md) for dependency boundaries, test expectations, and AI-agent safeguards. For architectural changes, explain the ownership decision and update the relevant architecture documentation.
