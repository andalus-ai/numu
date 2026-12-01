# M0-G: Foundation and Tenancy Build Gate

- **Status:** CI gate introduced; results are reported by GitHub Actions
- **Scope:** Core Foundation and canonical Core-owned Tenancy
- **Related:** ADR-003, Maven Reactor CI Baseline, Maven BOM Ownership

## Why this gate is separate

The repository contains multiple Maven reactors. A successful Maven model validation does not prove that Java sources compile or that tests pass. Foundation and Tenancy form a useful first build boundary because Tenancy consumes Foundation's published artifacts while remaining a separately invocable reactor.

## Verification sequence

1. Run Maven install on core/foundation/pom.xml.
   - Compiles and tests all five Foundation modules.
   - Installs their artifacts into the runner's local Maven repository.
2. Run Maven verify on common/tenancy/pom.xml.
   - Compiles the canonical Tenancy domain, SPI, application, and adapter modules.
   - Executes tests configured in the Tenancy reactor.
   - Resolves Foundation dependencies from the preceding local install.
3. Upload Surefire and Failsafe reports even when a build fails.

The workflow uses Java 21 and the Maven HTTP retry handler to tolerate transient repository throttling. Retries do not convert a persistent dependency or compilation failure into success.

## Ownership and compatibility

Tenancy remains canonical Core-owned source under common/tenancy and is included in the Core reactor. This workflow does not move or duplicate Tenancy code. It tests the independent reactor entry point as a packaging/consumer boundary, using Foundation's actual Maven artifacts.

## What this gate does not claim

- It does not validate all Core modules or extracted capability repositories.
- It does not run database-backed integration tests unless those tests are already configured in the two reactors.
- It does not publish artifacts to GitHub Packages.
- It does not replace the broader Maven model/topology checks.

## Next verification layers

After this gate is stable, add separately scoped compile/test jobs for the remaining Core infrastructure reactors, prioritizing Event, Reliability, Observability, Cache, and Runtime. Keep Quarkus adapter/reactor issues isolated from the pure Foundation and Tenancy gates.
