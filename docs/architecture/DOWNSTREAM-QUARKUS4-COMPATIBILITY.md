# Downstream Quarkus 4 Compatibility Inventory

- **Review date:** 2026-12-14
- **Core baseline:** Quarkus 4.0.1, Java 21
- **Status:** Initial repository metadata inventory; downstream builds are not yet certified.
- **Evidence scope:** Root `AGENTS.md`, Core shared parent POM, and root Maven POMs / agent guidance fetched from each listed repository's `main` branch.

## Purpose

The Core Quarkus 4 upgrade changes the shared Maven platform contract. Extracted repositories must be classified by the actual parent POM they consume before a compatibility claim or coordinated version change is made.

The `numou-parent` artifact and the historical `numou-framework` artifact are not interchangeable. Do not infer that a repository inherits Quarkus 4.0.1 merely because it references Numou Core or has a Quarkus dependency.

## Repository inventory

| Repository | Observed root build metadata | Quarkus 4.0.1 inheritance | Current assessment |
|---|---|---|---|
| `numou-identity` | Parent `numou-parent:0.1.0-SNAPSHOT`, empty `relativePath`; imports `numou-bom` | Expected through the current shared parent | Candidate for downstream build gate; no build run in this inventory |
| `numou-security` | Parent `numou-parent:0.1.0-SNAPSHOT`, empty `relativePath`; imports `numou-bom` | Expected through the current shared parent | Candidate for downstream build gate; no build run in this inventory |
| `numou-workforce` | Parent `numou-parent:0.1.0-SNAPSHOT`, empty `relativePath` | Expected through the current shared parent | Candidate for downstream build gate; no build run in this inventory |
| `numou-mobility` | Parent `numou-parent:0.1.0-SNAPSHOT`, empty `relativePath`; imports `numou-bom` | Expected through the current shared parent | Candidate for downstream build gate; no build run in this inventory |
| `numou-construction` | Parent `numou-parent:0.1.0-SNAPSHOT`, empty `relativePath` | Expected through the current shared parent | Candidate for downstream build gate; no build run in this inventory |
| `numou-social` | Parent `numou-framework:0.1.0-SNAPSHOT`; explicitly sets `quarkus.platform.version=4.0.2` | No; explicit 4.0.2 override | **Version divergence** from Core 4.0.1. Decide whether Social is intentionally on 4.0.2 or should align before declaring platform-wide compatibility |
| `numou-finance` | Parent `numou-framework:0.1.0-SNAPSHOT`; no local parent path | Not established by this root POM | Historical parent line; resolve the published parent and effective BOM before testing |
| `numou-asset` | Parent `numou-framework:0.1.0-SNAPSHOT`; relative path `../core/framework/pom.xml` | Not established; path is repository-relative and must be checked in the extracted repository | Verify effective parent resolution; do not assume the old monorepo path exists |
| `numou-product` | Parent `numou-framework:0.1.0-SNAPSHOT`; relative path `../core/framework/pom.xml` | Not established | Verify effective parent resolution and Quarkus extension versions |
| `numou-survey` | Parent `numou-framework:0.1.0-SNAPSHOT`; relative path `../core/framework/pom.xml` | Not established | Verify effective parent resolution and Quarkus extension versions |
| `numou-commerce` | Parent `numou-framework:0.1.0-SNAPSHOT`; relative path `../core/framework/pom.xml` | Not established | Verify effective parent resolution and Quarkus extension versions |
| `numou-history` | Root aggregator declares Java 21; no parent or Quarkus platform version in root POM | No shared-parent inheritance shown | Treat as an independently managed build until its module POMs are inventoried |
| `numou-leaderboard` | Root aggregator has no parent; Java 21 and library versions are managed locally | No shared-parent inheritance shown | No Quarkus dependency is declared in the root aggregator; verify module POMs before assigning a runtime status |
| `numou-document` | Root `pom.xml` not found at inspected path | Unknown | Locate actual reactor root and inspect parent chain before classifying |
| `numou-logistics` | Root `pom.xml` not found at inspected path | Unknown | Locate actual reactor root and inspect parent chain before classifying |

**Important:** “Expected through the current shared parent” is a metadata conclusion, not a successful Maven build. It assumes the repository resolves the published `numou-parent` version built from Core. Effective-POM and dependency-resolution checks remain required.

## Compatibility rules

1. Core owns the canonical `numou-parent` version and its Quarkus BOM baseline. Consumers must not silently override the platform version.
2. Keep framework-neutral domain modules free of Quarkus dependencies. Only runtime and adapter modules should consume Quarkus extensions.
3. A repository using the historical `numou-framework` parent is not considered migrated to the shared-parent contract until its effective POM is verified and the parent migration is explicit.
4. A Quarkus version override must be documented with its compatibility reason, tested independently, and represented as a deliberate exception in this inventory.
5. Verify Jackson 3 source imports and dependency coordinates in every Quarkus 4 runtime/adapter module. Do not infer Jackson 3 compatibility from a BOM version alone.
6. Verify Hibernate ORM / Persistence, REST, CDI, Vert.x, Kafka, and OpenTelemetry integrations only where those extensions are actually used.
7. Do not pull extracted capability source back into Core to satisfy a downstream build. Publish and consume stable public artifacts.

## Required downstream verification

For each candidate repository:

- Resolve the effective parent and dependency management (`mvn help:effective-pom`).
- Record the effective `quarkus.platform.version`, Java release, and any local override.
- Run its documented root Maven reactor with tests; capture dependency-resolution and test results separately.
- For Quarkus-backed adapters, inspect dependency convergence and test runtime startup, not compilation alone.
- Verify Jackson 3 package/coordinate migration if the repository uses Quarkus REST/Jackson.
- Record the exact commit SHA, command, result, skipped tests, and external prerequisites.

A downstream compatibility release gate should run in the owning repository's CI. Core may publish the shared parent and BOM and maintain this inventory, but it should not make every capability's source tree part of the Core reactor.

## Immediate follow-up

1. Resolve the `numou-social` 4.0.2 override: either document an intentional exception or align it to Core's 4.0.1 after checking the Social build.
2. Migrate repositories still using `numou-framework` to the shared `numou-parent` contract in separate, owner-approved repository changes.
3. Locate the actual Document and Logistics reactor roots.
4. Add a downstream build matrix only after the repositories' parent chains, package publication and CI commands are confirmed.

