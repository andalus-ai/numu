# Maven BOM Ownership and Composition

- **Status:** Accepted implementation boundary; incremental adoption
- **Scope:** Core platform and in-repository Common, Tenancy, Quantity and Scheduling reactors
- **Related:** [ADR-003](ADR-003-reusable-capability-modules.md), [Capability Packaging and Composition](CAPABILITY-PACKAGING-AND-COMPOSITION.md), [Core Maven topology](CORE-MAVEN-DEPENDENCY-GRAPH.md)

## Purpose

A Maven BOM is a version-alignment catalog. It does not add managed artifacts as runtime dependencies. A BOM may describe artifacts owned by another capability, but it must not imply that the importing application needs every capability.

Keep the shared build parent, the platform composition BOM, and capability BOMs distinct:

- `numou-parent` defines shared build conventions.
- `numou-bom` is the existing platform/composition version catalog and remains the compatibility entry point.
- Capability BOMs manage only artifacts published by their owning capability.

## Current ownership

| BOM coordinate | Owning reactor | Managed artifacts | Purpose |
|---|---|---|---|
| `tech.kayys.numou:numou-bom` | Core | Existing platform and selectable capability catalog | Preserve the established platform composition/version-alignment contract |
| `tech.kayys.numou:numou-common-bom` | Common | Analytics and Communication | Align only Common-owned artifacts |
| `tech.kayys.numou:numou-tenancy-bom` | Core-owned Tenancy source under `common/tenancy` | Tenancy domain, SPI, application and adapter | Allow Tenancy to be selected independently |
| `tech.kayys.numou:numou-quantity-bom` | Quantity | Quantity domain | Allow Quantity to be selected independently |
| `tech.kayys.numou:numou-scheduling-bom` | Scheduling | Scheduling domain, SPI, application and adapter | Allow Scheduling to be selected independently |

All five BOMs use the repository's current `0.1.0-SNAPSHOT` version. Their artifactIds are unique within the repository. The capability BOMs are included in their owning reactor aggregators so they are built and validated with those artifacts.

## Composition rules

1. Import only the capability BOMs required by the product or runtime.
2. Import `numou-bom` when the application intentionally wants the broader Numou platform composition catalog.
3. Do not add managed entries as ordinary dependencies; dependency management must not make optional capabilities transitive.
4. A capability BOM manages only its own published artifacts. It does not copy the entire platform BOM.
5. Shared third-party versions and build plugins remain the responsibility of `numou-parent` unless an explicit platform runtime contract requires otherwise.
6. Keep the BOM artifactId stable after publication. A future rename requires a compatibility/deprecation plan and consumer inventory.

## Compatibility and migration

The Core `numou-bom` coordinate is retained. The duplicate POMs previously declaring that same GAV are now assigned capability-specific coordinates and narrowed to their owning modules. This resolves the in-repository coordinate collision without deleting capability source or changing the Core BOM's existing managed catalog.

No consumer migration is claimed by this document. Before release, verify that each BOM is published to the intended Maven repository, that consumers import the intended coordinate, and that a clean Maven repository can resolve the complete composition.

## Verification gates

- Static POM audit reports unique BOM GAVs and no missing module POMs.
- Architecture tests verify unique coordinates, expected managed artifact sets, and aggregator inclusion.
- Run Maven `validate`, `help:effective-pom`, and reactor package/tests for Core, Common, Tenancy, Quantity and Scheduling.
- Verify a consumer fixture can import each capability BOM independently and resolve only the dependencies it declares.
- Verify GitHub Packages publication and consumer compatibility before release.
