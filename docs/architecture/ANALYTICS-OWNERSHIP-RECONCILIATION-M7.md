# Analytics Ownership Reconciliation — M7

- **Repository:** `andalus-ai/numu`
- **Snapshot:** 2026-12-20
- **Decision:** preserve the current source; no accepted destination or migration evidence.
- **Scope:** live recursive tree, Maven POM hierarchy, Common reactor/BOM, domain source and organization repository/code searches.

## 1. Live source inventory

The recursive Git tree shows:

- `common/analytics/pom.xml`: nested aggregator `numou-analytics`, packaging `pom`, parent `numou-common`.
- `common/analytics/domain/pom.xml`: one child module, GAV `tech.kayys.numou:numou-analytics-domain:0.1.0-SNAPSHOT`.
- Domain parent relative path: `../pom.xml`.
- Domain dependency: `tech.kayys.numou:numou-foundation` at `${project.version}`.
- Nine production Java files: three identifiers, three domain models (Dashboard, KPIDefinition, ReportDefinition) and three value objects.
- No test source files or additional module trees are visible under `common/analytics`.

The domain models extend the shared Foundation aggregate/value-object abstractions. Dashboard embeds widgets with chart type, data source, query, dimensions, metrics, filters, layout and configuration. KPI definitions carry formula, unit, target/range, direction, frequency and data-source identifiers. ReportDefinition models report metadata. This is a definition/configuration domain; the inspected tree does not demonstrate query execution, metric computation, scheduled report execution, ingestion, storage, API delivery or visualization adapters.

## 2. Current Maven ownership

- `common/pom.xml` aggregates `bom`, `analytics` and `numou-communication`.
- `common/analytics/pom.xml` inherits from `numou-common`.
- `common/bom/pom.xml` manages `numou-analytics-domain` and `numou-communication-domain`.
- Analytics is therefore both a Common reactor child and a Common BOM-managed artifact.
- No independent Analytics BOM, dedicated workflow or separate destination build was established by this audit.

Removing Analytics from the Common reactor or BOM now would leave the current source's Maven ownership and version management unresolved.

## 3. Destination and consumer search

Organization repository search for `analytics`, `numou analytics` and `numou-analytics` returned no canonical Analytics repository. Scoped code searches for `numou-analytics-domain`, `tech.kayys.numou.analytics` and the principal model names returned no matching consumer files.

These searches are bounded by the accessible organization repositories and GitHub code-search indexing. They do not prove that no consumers, private repositories, generated references, release artifacts or external integrations exist. No destination source/test parity, independent CI, clean build, publication or consumer migration could be verified.

## 4. Ownership decision

Analytics is a business capability with its own dashboard, KPI and report-definition concepts. It does not belong in a neutral Common or Core/Foundation layer merely because the current implementation is small.

However, the existing module is not a complete Analytics platform. Do not conflate:
- dashboard and report definition/configuration;
- metric and semantic-model ownership;
- query planning/execution and data-source connectors;
- data ingestion, warehouse/lakehouse storage and transformation;
- report scheduling/delivery;
- visualization/rendering adapters.

These may be separately composed capabilities or adapters. Their ownership and contracts must be decided from actual consumers and invariants, not by expanding the current domain package indiscriminately.

**Decision:** retain `common/analytics`, its reactor inclusion and Common BOM entry. Do not create an empty destination, move files, remove source, or claim migration in M7.

## 5. Required extraction gates

1. Identify the canonical destination repository and owner; verify its live tree rather than relying on its name.
2. Define bounded contexts and public contracts for dashboard/report definitions, KPI/metric semantics, query execution, data-source connectors and delivery.
3. Preserve source API and test parity; add domain invariant tests (including tenant-scoped ownership/sharing and validation).
4. Define tenant isolation, authorization, audit/versioning, data-source credential handling and query safety at the application/adapter boundaries.
5. Establish the destination Maven parent/reactor/BOM coordinates and dependency direction; domain must remain framework/vendor neutral.
6. Add independent CI and a reproducible clean-checkout build; verify published artifacts and compatibility.
7. Inventory actual in-repository and external consumers, migrate them to public destination contracts, and verify their builds.
8. Only then remove the source reactor/BOM entries and delete obsolete source files in a separate reviewed migration step.

## 6. Verification limits

This was a GitHub tree/POM/source and search audit. No Maven checkout/build, tests, publication check or runtime integration test was executed. No CI pass is claimed. Search absence is not proof of no consumers.

## 7. Result

M7 establishes the current ownership boundary and a safe extraction gate. Analytics remains staged in the Numou Core repository; it is neither migrated nor verified.
