# Numou

Numou is a modular business platform organized around reusable business capabilities. Capabilities own business invariants and explicit contracts; applications compose them for their deployment and industry needs.

## Architecture principles

- **Capability-first boundaries:** each capability owns a coherent domain and publishes intentional contracts.
- **Neutral core, domain extensions:** keep reusable concepts industry-agnostic; put specialized semantics in extensions and adapters.
- **Explicit dependencies:** consume public contracts rather than another capability's persistence model or private implementation.
- **Deployment-neutral business rules:** the same rules should work in a standalone application, modular monolith, or distributed deployment. The Event foundation defaults to a shared in-memory bus for standalone/modular-monolith composition and requires explicitly configured transport adapters for microservices.
- **Verifiable boundaries:** use tests, architecture checks, and CI to detect accidental coupling.

These principles describe the intended architecture. Existing modules may still be migrating toward it.

## Start here

- [Event Foundation and deployment composition](core/event/README.md)
- [Event Delivery Topology](docs/architecture/EVENT-DELIVERY-TOPOLOGY.md)

- [Contributor and AI agent instructions](AGENTS.md)
- [Syirkah Ecosystem Capability Baseline](docs/architecture/SYIRKAH-ECOSYSTEM-CAPABILITY-BASELINE.md)
- [Numou vs HashMicro — Competitive Audit M0 baseline](docs/architecture/NUMOU-HASHMICRO-COMPETITIVE-AUDIT-M0.md)
- [ADR-003: Reusable capability modules across deployment topologies](docs/architecture/ADR-003-reusable-capability-modules.md)
- [Domain capability ownership matrix](docs/architecture/DOMAIN-CAPABILITY-MATRIX.md)
- [Core ownership and repository structure](docs/architecture/CORE-OWNERSHIP-AND-STRUCTURE.md)
- [Core and Common consolidation audit — 2027-01-01](docs/architecture/CORE-COMMON-CONSOLIDATION-AUDIT-2027-01-01.md)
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

## Event foundation and deployment topologies

Core Event provides transport-neutral envelopes and publisher/subscriber contracts. Standalone applications and modular monoliths use a shared in-memory bus by default; microservices select an explicitly configured distributed adapter. Both modes use the same contracts. The version-aware event-type allow-list is owned by Event SPI, with a reusable explicit registry implementation in Event Application. The in-memory adapter is non-durable and must not replace an outbox where delivery must survive process failure. See [Event adapter topology](core/event/event-adapter/README.md), [Event SPI](core/event/event-spi/README.md), and [Kafka adapter configuration](core/event/event-adapter-kafka/README.md).

## Capability catalog and ownership

The [Capability Catalog](docs/catalog/README.md) is the canonical discovery index for registered Numou platform and business capabilities. Its machine-readable registry is [capabilities.json](docs/catalog/capabilities.json), validated against [capabilities.schema.json](docs/catalog/capabilities.schema.json).

The [Domain Capability Matrix](docs/architecture/DOMAIN-CAPABILITY-MATRIX.md) remains normative for domain ownership, boundaries, dependencies and migration decisions. The catalog registers capabilities and reports their observed documentation/implementation status; repository existence is not evidence of source migration, successful builds, publication or production readiness.

**Core ownership:** andalus-ai/numu owns shared framework/Foundation, canonical Tenancy and platform composition. It does not absorb every business capability. New capabilities must be registered in the catalog and assigned one canonical owner before implementation or extraction.

Current property-development and delivery capability group:

| Capability | Canonical repository | Primary responsibility |
|---|---|---|
| Asset | [numou-asset](https://github.com/andalus-ai/numou-asset) | Generic asset identity and lifecycle |
| Project | [numou-project](https://github.com/andalus-ai/numou-project) | Generic project and portfolio lifecycle |
| Construction | [numou-construction](https://github.com/andalus-ai/numou-construction) | Construction-specific delivery and execution |
| Real Estate | [numou-real-estate](https://github.com/andalus-ai/numou-real-estate) | Property, parcels, buildings, units and property interests |
| Development | [numou-development](https://github.com/andalus-ai/numou-development) | Feasibility, development plans, gates and delivery handoffs |
| Partnership | [numou-partnership](https://github.com/andalus-ai/numou-partnership) | Multi-party collaboration and partnership lifecycle |
| Marketplace | [numou-marketplace](https://github.com/andalus-ai/numou-marketplace) | Listings, discovery, matching and offer orchestration |
| Analytics | [numou-analytic](https://github.com/andalus-ai/numou-analytic) | Tenant-governed analytical ingestion, metrics, queries, reporting and derived insights |

Do not infer capability maturity from a README or repository name. Follow the status fields in the catalog and the evidence gates in AGENTS.md.

## Contributing

Before changing code, inspect the owning capability's existing contract, implementation, tests, migrations, build metadata and consumers. Follow AGENTS.md for dependency boundaries, test expectations and AI-agent safeguards. For architectural changes, explain the ownership decision and update the relevant architecture documentation.
