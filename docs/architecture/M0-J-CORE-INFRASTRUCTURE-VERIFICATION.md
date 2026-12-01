# M0-J: Core Infrastructure Build and Test Gate

- **Status:** CI workflow added; results are reported by GitHub Actions
- **Scope:** Event domain/SPI/in-memory and Kafka adapters, Reliability contracts/application, Observability, Cache, Plugin, Workflow and Runtime
- **Build root:** `core/pom.xml`
- **Java:** 21
- **Related:** ADR-003, Maven Reactor CI Baseline, Core Maven Dependency Graph, M0-G Foundation/Tenancy gate

## Why this milestone

The M0-F baseline validates Maven project models and module/parent topology. The M0-G/M0-I gate proves Foundation and canonical Tenancy compile and test as separate reactors. Neither establishes that the remaining reusable Core infrastructure compiles or that its tests pass.

M0-J adds bounded compile/test jobs against the actual Core reactor. Each job selects only its target projects and Maven's required upstream dependency closure (`-am`). This avoids turning the CI gate into an unconditional build of every module in the repository.

## Verification groups

| Group | Selected projects | Scope |
|---|---|---|
| Event | Event domain, SPI, in-memory adapter, Kafka adapter | Transport-neutral event contracts and independently buildable adapters |
| Reliability contracts/application | Reliability API, SPI, application | Idempotency, retry, outbox/inbox contracts and orchestration |
| Observability | API, application, adapter | Health, telemetry context, metrics/tracing adapters |
| Cache | API and Caffeine adapter | Tenant-safe cache port and in-process adapter |
| Composition runtime | Plugin, Workflow, Runtime host, Quarkus runtime adapter | Capability composition and host lifecycle |

Every group runs `verify` from the Core aggregator with `-pl` and `-am`. Java compilation, configured unit tests, packaging and Maven verification are therefore part of the gate. Jobs run independently so one infrastructure group's failure does not hide the results from the others.

## Evidence-driven corrections

The initial CI run found two concrete source/build defects:

- `numou-reliability-api`'s `OutboxEntryDiagnosticTest` imports AssertJ but the module POM did not declare `assertj-core`. M0-J adds the missing test-scoped dependency, using the version managed by the shared parent.
- `ApplicationRuntimeSession` used `Set` without importing it and referenced `providerId` without declaring the loop variable. M0-J fixes compilation, exposes the in-progress shutdown state, disables capability routing at the start of shutdown, and skips providers already stopped successfully on a retry.
- The plugin runtime tests had malformed newline escapes, missing fixture fields, and a recording metrics variable typed too broadly. M0-J repairs those test fixtures without weakening assertions.
- Capability resolution now preflights transitive requirements in manifest declaration order so a previously selected provider produces a precise version-conflict diagnostic instead of an order-dependent generic missing-provider error.
- The Application manifest JSON Schema now allows duplicate capability entries to reach semantic validation, which reports stable duplicate/conflicting-range violations. Permissions and navigation uniqueness constraints remain in the schema.
- Quarkus 4's Vert.x runtime exposed an incompatible explicit Mutiny 2.6.2 override (`NoSuchMethodError` for `Infrastructure.setDefaultExecutor(Executor, boolean)`). The shared parent and Core now defer Mutiny version selection to the imported Quarkus 4.0.1 BOM so compile-time and runtime APIs remain aligned.

The initial Cache and Observability groups passed. Reliability contracts/application passed after the AssertJ correction. The runtime group also exposed malformed literal `\\n` sequences in `ApplicationRuntimeCoordinatorTest.java` and incomplete test fixtures; these are repaired. The next test run reached four behavioral failures and identified real defects: shutdown did not disable routing until fully stopped, startup errors hid their root-cause detail, transitive provider constraints were evaluated in lexical rather than declaration order, and JSON Schema's `uniqueItems` masked the manifest validator's more useful duplicate/conflict diagnostics. M0-J corrects these behaviors and reruns the complete group.

## Explicit exclusions and ownership

- `event-application` and `event-adapter-postgres` are temporarily excluded. The application replay port/tests and the PostgreSQL adapter implementation both reference `DeadLetterReplayRecord`, `DeadLetterSourceKey`, `DeadLetterReplayClaim` and a replay service that are absent from the repository tree. The SQL migration and adapter skeleton do not constitute a complete replay lifecycle. This is an incomplete dead-letter replay feature, not a Maven or dependency-resolution problem. Restore the application models/service and durable adapter together in a dedicated follow-up; do not add placeholder types merely to make the reactor compile.
- `reliability-adapter` is not included in this first gate. Its POM currently depends on `numou-security-spi`, whose source is no longer part of the Core reactor after capability decomposition. Do not reintroduce Security source or add a private implementation to Core merely to satisfy this build. Adapter verification needs an independently published Security contract and an explicit package-resolution/consumer strategy.
- Database-backed integration tests are only claimed when the selected module already configures and executes them. Docker-dependent tests may run on GitHub-hosted Ubuntu; failures must be classified from their actual logs.
- This workflow does not build extracted capability repositories or publish artifacts.
- It does not change capability ownership, public contracts, schemas, or runtime behavior.

## Acceptance

1. All five matrix groups complete Maven `verify` successfully, or each remaining failure is captured as an explicit follow-up with its owning boundary.
2. No tests or architecture checks are disabled to obtain a green result.
3. Core remains application-neutral and does not regain extracted business capabilities.
4. The Quarkus 4 upgrade workflow is evaluated independently; its result is not inferred from the Maven model or topology checks.
