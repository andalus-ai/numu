# Maven Reactor CI Baseline

- **Status:** Implemented baseline; expanded build/test coverage remains incremental
- **Related:** [ADR-003](ADR-003-reusable-capability-modules.md), [Maven BOM ownership](MAVEN-BOM-OWNERSHIP.md), [Core Maven dependency graph](CORE-MAVEN-DEPENDENCY-GRAPH.md)

## Repository build shape

This repository has multiple Maven reactor roots and intentionally has no repository-root `pom.xml`. CI must invoke maintained entry points explicitly; a path appearing in an old workflow is not evidence that its reactor still exists.

The current CI baseline validates these maintained reactor roots:

| Reactor | Entry point | Coverage |
|---|---|---|
| Shared Maven parent | `core/parent/pom.xml` | Standalone POM model validation |
| Core + canonical Tenancy | `core/pom.xml` | Recursive Maven model validation |
| Common | `common/pom.xml` | Recursive Maven model validation |
| Quantity | `common/quantity/pom.xml` | Recursive Maven model validation |
| Scheduling | `common/scheduling/pom.xml` | Recursive Maven model validation |

The static topology verifier traverses module declarations from these roots and checks every reachable module POM and local parent `relativePath`. It deliberately does not treat every historical POM in the tree as an active reactor.

## CI ownership boundary

The former monolithic `Numou CI` workflow invoked numerous paths such as `core/framework/parent/pom.xml`, `identity/pom.xml`, `finance/pom.xml`, and `security/pom.xml`. The live tree no longer contains those Maven entry points. The parent-install step failed before downstream tests could start, so those jobs did not provide meaningful verification of the current monorepo.

The refreshed workflow keeps repository-level architecture and boundary checks, and runs Maven model validation against the five maintained entry points above. Capability repositories extracted from this monorepo must own their own build/test workflows; this repository must not simulate their CI by referencing absent directories.

## Foundation and Tenancy consumer gate

The separate [Foundation and Tenancy verification workflow](../../.github/workflows/foundation-tenancy-verification.yml) performs a real cross-reactor consumer build:

1. Install `core/parent/pom.xml`, the repository-neutral shared Maven parent.
2. Install `core/pom.xml` with Maven's `-N` option, publishing only the `numou-framework` parent POM without recursively building Core.
3. Build, test and install `core/foundation/pom.xml`.
4. Build and verify `common/tenancy/pom.xml` against the installed Foundation artifacts.

The parent-install steps are required because Maven consumers resolve the complete parent chain embedded in an installed artifact's POM. Installing only the Foundation child artifacts is insufficient when the consuming Tenancy reactor runs independently.

## Verification scope and limits

- Static topology validation confirms reachable module declarations and local parent paths.
- Maven `validate` confirms Maven can construct the project models for the selected reactors.
- The Foundation/Tenancy workflow adds compilation, configured test execution, packaging/install and an independent Tenancy consumer build.
- These checks do **not** claim all Core modules compile, database-backed integration tests pass, artifacts are published remotely, or extracted capability repositories are compatible.
- Follow-up milestones should add `test` / `verify` coverage per remaining Core reactor after resolving its dependency and environment prerequisites, then add clean consumer fixtures for published BOMs.

## Explicitly excluded legacy POM

`core/--pom.xml` is a historical, non-root POM whose module declaration points to `core/Framework`; it is not included by any maintained reactor root and is not used by CI. Its retirement or restoration is a separate inventory decision, not silently folded into this milestone.


## M0-H: Stabilize Foundation/Tenancy build tooling

The first Foundation/Tenancy build gate reached Maven project scanning but stopped before compilation because the runner attempted to resolve `maven-install-plugin:3.2.0` and Maven Central returned “artifact not found”. The lifecycle plugin version was implicit, making the selected version dependent on the Maven distribution used by the runner.

M0-H makes the install lifecycle plugin explicit in the shared Maven parent and pins it to `3.1.4`, a published Maven 3-compatible release. This affects build tooling only; it does not change application dependencies or runtime behavior. The Foundation workflow continues to run `install` followed by the independent Tenancy `verify` reactor.

The workflow concurrency group also uses the GitHub Actions expression directly so runs are grouped per ref rather than sharing a literal string.

Acceptance: CI must resolve the pinned install plugin, complete the Foundation build/test/install step, then execute the canonical Tenancy verification step. A successful Maven model validation alone is not sufficient.
