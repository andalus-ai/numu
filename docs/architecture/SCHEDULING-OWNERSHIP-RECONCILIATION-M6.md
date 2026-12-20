# Scheduling Ownership Reconciliation — M6

- **Snapshot:** 2026-12-20
- **Source repository:** `andalus-ai/numu`
- **Candidate consumer:** `andalus-ai/numou-workforce`
- **Branch:** `docs/scheduling-ownership-reconciliation-m6`
- **Decision:** Scheduling is a separate, resource-agnostic capability. Workforce is a consumer/constraint provider, not its canonical owner.
- **Transfer status:** no accepted destination repository found; preserve source implementation.

## Executive result

The earlier M2 audit proposed moving Scheduling into Workforce. The live Workforce repository explicitly contradicts that proposal:

- Workforce `AGENTS.md` says not to move canonical Scheduling ownership into Workforce.
- Workforce `README.md` says Scheduling owns generic resource scheduling and availability; Workforce may provide worker/resource references and workforce-specific constraints.
- Workforce `DOMAIN-CAPABILITY-MATRIX.md` lists Scheduling as an external capability and describes worker availability/shift coordination as Workforce's interaction with it.
- Workforce's root Maven reactor has no Scheduling module.

Therefore **do not transfer `common/scheduling` into `numou-workforce`**. Doing so would violate the destination repository's own ownership contract and risk coupling generic scheduling to HR/workforce lifecycle.

Repository search for `numou-scheduling` in the `andalus-ai` organization did not surface a dedicated destination repository. This is a search result, not proof that no private/unindexed repository exists. No destination acceptance can be claimed.

## Source inventory

The live recursive tree contains 42 entries under `common/scheduling/`: 35 Java source/test files and six Maven POMs (plus `.gitignore`).

### Maven structure

- Root artifact: `tech.kayys.numou:numou-scheduling` (packaging `pom`).
- Parent: `numou-parent:0.1.0-SNAPSHOT`, relative path `../../core/parent/pom.xml`.
- Modules: `bom`, `scheduling-domain`, `scheduling-spi`, `scheduling-application`, `scheduling-adapter`.
- BOM artifact: `numou-scheduling-bom`; manages Domain, SPI, Application and Adapter artifacts.
- Domain depends on Foundation and has JUnit/AssertJ tests.
- SPI depends on Scheduling Domain.
- Application depends on Domain, SPI, Foundation Application and Mutiny; JUnit/AssertJ test dependencies are declared.
- Adapter depends on Domain and SPI; it currently provides in-memory repositories.

### Source capability shape

- Domain models: WorkPattern, Schedule, Shift and ResourceAvailability, identifiers/status/type values and domain events.
- SPI: repository ports for WorkPattern, Schedule, Shift and ResourceAvailability.
- Application: CreateSchedule command/handler.
- Adapter: in-memory implementations for schedule, shift, work-pattern and resource-availability repositories.
- Visible tests: Scheduling domain test and in-memory repository adapter test.

### Gaps

- Only two test classes are visible for this multi-module capability.
- No durable persistence adapter or migration module is visible; current adapter implementations are in-memory.
- No dedicated Scheduling CI workflow was found in the source repository tree.
- No evidence of a published Scheduling artifact or verified independent clean-checkout Maven build was established by this repository-tree audit.
- No exact Scheduling artifact references were found by GitHub code search scoped to `numou-workforce`; its BOM nevertheless lists the four Scheduling artifacts. This is not proof of a working dependency or a complete consumer inventory.

## Workforce integration boundary

Workforce already expresses the intended separation:

- Scheduling owns generic schedules, shifts, resource availability and resource-agnostic scheduling invariants.
- Workforce owns Worker, Employment, positions and workforce lifecycle.
- Workforce may provide a worker/resource reference and workforce-specific eligibility, labor rules, qualifications, employment status or availability constraints through explicit contracts.
- Scheduling must not depend on Workforce domain or persistence classes.
- Workforce should consume Scheduling public artifacts/contracts, or exchange versioned events/API contracts across deployment boundaries.
- A worker UUID alone must not imply authorization or tenant scope. Workforce must continue to derive tenant context from its trusted tenant-context provider and enforce its own authorization/data boundaries.

The Workforce BOM currently manages:
- `numou-scheduling-domain`
- `numou-scheduling-spi`
- `numou-scheduling-application`
- `numou-scheduling-adapter`

However, the Workforce root reactor does not include Scheduling and the scoped code search found no direct artifact references. The BOM entries are dependency-alignment metadata only; they do not establish that Scheduling is published, resolvable or consumed.

## Correct ownership and target

Keep Scheduling as a distinct capability with a future canonical repository such as `andalus-ai/numou-scheduling` if/when that repository is intentionally created and populated. Do not create an empty placeholder or move the implementation to Workforce merely to match an old roadmap sentence.

A dedicated Scheduling repository should own:
1. Resource-agnostic schedule, shift, work-pattern and availability domain invariants.
2. Public SPI/application contracts and versioned integration contracts.
3. Persistence adapters and migrations for durable schedule state.
4. Capability BOM, Maven reactor, CI, release and artifact publication.
5. Tenant-aware repository semantics and idempotent event handling where applicable.

Workforce should own only its own constraints and workforce-specific adapters/policies. It should not own generic scheduling persistence or duplicate Schedule/Shift aggregates.

## Transfer acceptance gates

Before moving the source out of `numu`:

1. Confirm or create the dedicated Scheduling repository with explicit ownership and repository-level `AGENTS.md`.
2. Transfer all source, tests, POMs, docs and history (or record an exact source commit and complete manifest).
3. Reconcile the Maven parent, reactor and capability BOM against published Core parent/Foundation contracts; no external relative paths.
4. Add durable persistence/migrations or explicitly scope and document the supported persistence contract; in-memory adapters alone are not production persistence.
5. Add domain, application, adapter, tenant-isolation, concurrency/idempotency and architecture tests.
6. Add independent CI and prove a clean checkout `mvn verify` without locally installed snapshots.
7. Publish versioned artifacts and verify a real downstream consumer, including Workforce if it needs the capability.
8. Audit all consumers and update BOMs/matrices/workflows; remove old source only in a separate reviewed cleanup step.

## M6 decision

- Reclassify Scheduling from "Workforce-owned" to "independent resource scheduling capability".
- Keep `common/scheduling` intact and outside `common/pom.xml`; its own nested reactor remains the current source build boundary.
- Do not move Scheduling into Workforce.
- Treat Workforce BOM entries as an unverified consumer integration point pending artifact publication and a real dependency/build.
- Correct the old M6 cleanup roadmap. The next implementation milestone is a dedicated Scheduling repository/build/persistence/CI plan, not a Workforce source move.
