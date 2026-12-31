# Numou Core

This directory is the canonical Maven reactor for the Numou platform foundation.

Numou Core owns the shared build parent and platform BOM, Foundation, Tenancy, platform infrastructure and runtime composition. The optional Application Platform is maintained under `core/application-platform/` with its own reactor and CI; it is deliberately not included in the base `core/pom.xml` reactor. It does not own every business capability in the Numou ecosystem.

## Build entry point

Run Maven from this directory:

```bash
mvn -f core/pom.xml validate
```

Use the module-specific reactor and CI workflow for focused builds and tests. The repository intentionally has no root `pom.xml`.

## Ownership and module boundaries

The authoritative module ownership and classification are maintained in:

- [Core module inventory](../docs/architecture/CORE-MODULE-INVENTORY.md)
- [Core dependency matrix](../docs/architecture/CORE-DEPENDENCY-MATRIX.md)
- [Core Maven reactor topology](../docs/architecture/CORE-MAVEN-DEPENDENCY-GRAPH.md)
- [Domain capability ownership matrix](../docs/architecture/DOMAIN-CAPABILITY-MATRIX.md)
- [Maven BOM ownership](../docs/architecture/MAVEN-BOM-OWNERSHIP.md)
- [Capability packaging and composition](../docs/architecture/CAPABILITY-PACKAGING-AND-COMPOSITION.md)
- [M37 durable scope lease contract and PostgreSQL adapter](../docs/architecture/NUMOU-DURABLE-SCOPE-LEASES-M37.md)

## Dependency direction

Keep domain code framework- and infrastructure-independent. Application code owns use cases and ports; adapters implement those ports; runtime modules compose selected capabilities and adapters.

```text
Host application / runtime
  -> selected capability application contracts
       -> capability domain
       -> capability-owned ports

Adapters
  -> public contracts they implement
```

Do not add extracted business capability implementations to the Core reactor merely to make them convenient to consume. Host applications select and compose the capabilities they need.
