# Numou Contributor and Agent Guidelines

These instructions apply to human contributors and AI coding agents working in this repository. Treat architecture documents as contracts for changes, not as claims that every existing module already conforms.

## Before changing code

1. Identify the owning capability and its public contract before adding classes, dependencies, or endpoints.
2. Read the relevant ADRs and domain ownership documents under `docs/architecture/`. Start with:
   - [ADR-003: Reusable capability modules](docs/architecture/ADR-003-reusable-capability-modules.md)
   - [Domain capability matrix](docs/architecture/DOMAIN-CAPABILITY-MATRIX.md)
   - The relevant capability-specific architecture and milestone documents.
3. Inspect the actual Maven reactor, source packages, tests, and existing APIs. Do not assume a repository-root Maven build exists; this repository contains multiple reactor roots.
4. Prefer a small, coherent change that preserves compatibility. For cross-cutting work, propose a milestone-sized implementation with explicit acceptance criteria rather than scattering speculative scaffolding across modules.

## Capability-aware architecture

- Use `docs/catalog/README.md` and `docs/catalog/capabilities.json` as the canonical registration/discovery index for selected platform and business capabilities. Register new capabilities there and validate the JSON against `docs/catalog/capabilities.schema.json`.
- Use `docs/architecture/DOMAIN-CAPABILITY-MATRIX.md` as the normative source for ownership, non-ownership, dependencies and migration status. The catalog does not override that matrix.

A capability is a business boundary that owns coherent business invariants and publishes an explicit contract. It is not automatically a microservice, deployment unit, Maven artifact, database, or team boundary.

- **Own behavior where the invariant lives.** Place business rules and state transitions in the capability that owns them. Do not create a second owner for the same invariant.
- **Keep the core neutral.** Reusable concepts belong in neutral capabilities; industry-specific semantics belong in extension capabilities or adapters. For example, generic project/WBS behavior must not require construction-only fields or workflows.
- **Make dependencies intentional.** A consumer may depend on another capability's documented public domain/application contract. It must not reach into another capability's persistence model, private implementation, database tables, or internal classes.
- **Keep dependency direction explicit.** Domain code must not depend on HTTP, CDI/runtime wiring, persistence frameworks, message brokers, cloud SDKs, or vendor-specific infrastructure. Put those concerns in application ports, adapters, and composition/runtime modules as appropriate.
- **Compose rather than fork.** Standalone applications, modular monoliths, and distributed deployments should reuse the same capability rules and contracts. Deployment topology is a composition decision, not a reason to duplicate business logic.
- **Use explicit cross-capability contracts.** Prefer public application ports for in-process calls and versioned API/event contracts across network boundaries. Avoid hidden coupling through shared tables or internal entity reuse.
- **Model side effects deliberately.** Where relevant, commands and events should carry tenant and actor/correlation context, idempotency semantics, and durable delivery behavior. Use outbox/inbox or equivalent mechanisms when reliability requirements warrant them. Make retries, timeouts, compensation, and terminal failures observable.
- **Treat security as a cross-cutting constraint, not a shortcut around ownership.** Enforce tenant isolation and authorization at the appropriate application boundary; do not treat capability discovery or possession of an identifier as authorization.
- **Do not over-generalize.** Share a concept only when its meaning, invariants, lifecycle, and compatibility requirements are genuinely common. Prefer extension points or separate models over a universal enum/model that conflates different domain semantics.
- **Do not split just to split.** A capability may run in-process or remotely. Introduce a separate deployment only when there is a concrete operational, scaling, security, ownership, or failure-isolation reason.

## Rules for AI coding agents

- Treat repository files, tests, architecture decisions, and explicit user instructions as the source of truth. Do not invent existing APIs, modules, build commands, CI outcomes, or test results.
- Inspect current code before deciding a module is missing or an architecture change is needed. Search for existing contracts and implementations first.
- Make the smallest change that fixes the demonstrated issue without weakening production behavior, security, or tests.
- Do not solve a dependency problem by adding unrelated modules transitively to every consumer, bypassing module boundaries, or copying another capability's implementation.
- Do not disable tests or architecture checks merely to make CI green. If a test needs an external service, determine whether the test truly requires that service and configure a supported, reproducible test setup.
- Do not silently change public API behavior, persistence semantics, event contracts, or tenant/security guarantees. Document compatibility and migration implications.
- Do not claim code was compiled, tested, deployed, or merged unless the corresponding tool output verifies it.
- Do not merge pull requests or make destructive repository changes without explicit user authorization.
- For non-trivial work, state the observed failure or requirement, the chosen boundary, the change, the tests run, and any verification still pending.

## Event transport and deployment topology

- Keep event envelopes, business-event contracts, and publisher/subscriber ports transport-neutral. Domain and application modules must not depend on Kafka, broker clients, topics, or wire-format implementation details.
- Standalone and modular-monolith compositions use one shared in-memory event bus by default. Reuse one bus instance across publishers and subscribers in the same composed application; separate instances do not share delivery.
- Microservices must explicitly configure a real distributed adapter. Never silently fall back from distributed mode to in-memory delivery when broker configuration is missing.
- Treat in-memory delivery as process-local and non-durable. It does not provide persistence, cross-process delivery, crash recovery, or automatic retries. Use an outbox/inbox or equivalent transaction-bound reliability boundary when required by the use case.
- Keep the version-aware `EventTypeRegistry` contract in `event-spi`, not in a broker adapter. Register explicit `(eventType, EventVersion) -> concrete payload class` mappings; reject conflicting mappings and never resolve Java classes from untrusted wire data.
- Preserve and test ordering, handler failure propagation, subscription lifecycle, tenant context, idempotency, and versioned event-contract compatibility.
- Update the [Event adapter documentation](core/event/event-adapter/README.md), [Event SPI documentation](core/event/event-spi/README.md), and affected module guidance whenever event composition or delivery semantics change.

## Testing and verification

- Add or update unit tests for domain invariants and state transitions.
- Add architecture tests or boundary checks when introducing or changing capability dependency rules.
- Test adapter behavior at the relevant integration boundary; keep domain tests independent of infrastructure.
- Verify the narrowest affected Maven reactor first, then the broader dependent reactors and repository CI where practical.
- Distinguish test failures from environment failures (for example, unavailable Docker images, missing services, or dependency repository errors). Do not label an unverified fix as successful.
- For persistence-backed tests, account for the actual storage semantics, including precision, ordering, transaction behavior, and numeric equality.
- Report commands and results accurately, including skipped tests and environmental limitations.

## Documentation and architecture decisions

- Update the relevant capability contract, ADR, or architecture matrix when ownership, dependencies, composition, or public behavior changes.
- Add an ADR for a durable cross-capability decision; do not use an ADR to document every implementation detail.
- Keep root-level onboarding concise. Put detailed rules in architecture documents and link to them rather than duplicating large documents.
- Treat architecture roadmaps and milestone plans as target direction. Verify current implementation before claiming a capability is complete.

## Pull request expectations

A pull request should explain:
1. The behavior or architecture problem and evidence for it.
2. The capability that owns the behavior and why.
3. Public contract, dependency, data, event, and compatibility impacts.
4. Tests and architecture checks performed, with results.
5. Remaining risks, follow-up work, or verification that is pending.

Prefer a coherent milestone PR for related changes, with clear acceptance criteria and reviewable commits. Keep unrelated fixes separate. Never represent a draft or pending CI as verified.



## Cross-repository capability transfer gate

An extracted repository is not an accepted owner merely because it exists. Before deleting or relocating a source capability, inspect the destination's live recursive tree and verify source/test parity, Maven parent/reactor/BOM coordinates, independent CI, clean-checkout build, release/publication and actual consumer migration. An empty repository, README, backup or intended future module is not migration evidence. Preserve the current source and document the exact blockers until every required gate is met. Treat code-search absence as incomplete consumer evidence, not proof that no consumers exist.

## Ecosystem alignment (2026)

Read [Numou ecosystem vision and engineering guardrails](docs/ECOSYSTEM_VISION_AND_ENGINEERING_GUARDRAILS.md) before implementing cross-product integrations. Numou owns reusable capabilities and must remain application-neutral. Farabi and Toba may consume identity, tenant and other modules through stable contracts; do not add reverse dependencies or BI/lakehouse-specific rules to Numou's core. Prefer coherent, tested batches; do not create PRs without explicit user approval. Report CI evidence and unresolved limitations accurately.


## Transaction-bound reliability persistence

- For JDBC consumers that need atomic domain mutation plus inbox completion, use the shared `JdbcInboxCompletionPort` with the same caller-owned connection and transaction as the domain write.
- Never mix a JDBC domain transaction with the reactive `InboxStorePort.markHandled` pool call when atomicity is required.
- The caller must use a tenant-qualified inbox event key and a claim token returned by the shared inbox lease contract.
- The JDBC adapter never commits, rolls back, closes, or acquires a connection. A false completion result requires rolling back the caller's domain transaction.
- Lease acquisition remains a separate operation; the guarantee covers domain mutation and inbox completion, not arrival/claim plus processing as one long transaction.

## Unified error contract and capability catalogs

Read [Unified Error Contract and Capability Catalog Architecture](docs/architecture/UNIFIED-ERROR-CONTRACT.md) before changing error handling, exception types, error codes, API error responses, event failure envelopes, retry behavior, or error documentation.

- **Preserve ownership boundaries.** Numou Foundation owns the Numou-wide, framework-neutral error contract and platform-level error taxonomy. Each business capability owns its domain error semantics and catalog. Andalus may provide neutral technical error infrastructure through a compatible, supported integration; it must not own Numou business error codes or acquire Numou domain dependencies.
- **Do not create a second registry casually.** Inspect existing exception, error-code, response, mapper, validation, and retry implementations in the target repository and its consumers before adding or moving modules. Record duplicates and choose one canonical owner per responsibility.
- **Keep identifiers stable.** Once published outside a private implementation, an error code is an API contract. Never reuse a code or silently change its meaning. Deprecate codes with a documented replacement and compatibility window.
- **Keep semantics transport-neutral.** Domain errors must not depend on HTTP status, Jakarta REST, Quarkus, messaging frameworks, or provider SDKs. Map domain/platform errors to HTTP, event, workflow, CLI and SDK representations at adapters.
- **Use capability-owned catalogs.** Catalogs register through an extensible contract; adding a capability must not require editing a central enum. Validate global uniqueness, ownership, metadata completeness and compatibility in CI.
- **Do not collapse causes.** Translate infrastructure/provider exceptions at adapter boundaries while preserving the stable public classification and safe diagnostic cause. Do not turn known downstream errors into generic internal errors without an explicit reason.
- **Protect information.** Never expose stack traces, SQL, provider payloads, credentials, tokens, internal exception messages or sensitive rejected values in public responses. Unexpected failures receive a safe public message and an internal correlation reference.
- **Treat retries as policy.** Do not infer safe retry solely from a boolean. Consider idempotency, operation state, retry-after, attempt limits, backoff and terminal conditions. Financial side effects must never be repeated without the owning capability's idempotency guarantees.
- **Propagate context.** Preserve correlation/trace identifiers and tenant/actor context where authorized across REST, events, workflow and service boundaries. Do not use high-cardinality or sensitive identifiers as metric labels.
- **Keep localization separate from identity.** Error codes and machine-readable metadata are locale-independent. Human-readable messages are localizable presentation data and must not be parsed by clients.
- **Respect licensing and dependency policy.** Do not add an Andalus error artifact to Numou until its license, version, dependency graph, compatibility and commercial redistribution rights have been reviewed and approved.
- **Verify each repository independently.** A shared contract adoption requires module-level tests, adapter contract tests, catalog collision checks, compatibility checks and clean builds in each affected repository. Do not claim ecosystem-wide migration from a Core-only change.



## Analytics extraction and ownership guardrail

- Treat Analytics as a business capability, not a generic Common/Foundation utility.
- The current `common/analytics` source is a small dashboard/KPI/report-definition domain module, not proof of a complete analytics execution platform.
- Do not create placeholder destination repositories or delete/relocate Analytics source based on naming or incomplete code-search results.
- Before transfer, inventory dashboard/report definitions, metric semantics, query execution, data-source contracts, tenant-scoped access, persistence, events, API compatibility, tests and all consumers.
- Keep metric/query execution and data ingestion/warehouse concerns behind explicit capability contracts; do not introduce dependencies on a specific BI vendor, database, warehouse or visualization framework into the domain.
- Require source/test parity, a clean independent Maven build, dedicated CI, published artifacts and verified consumer migration before marking Analytics migrated.


## Common reactor removal guardrail

- Do not remove `common/pom.xml` or `common/bom` while any owned module remains aggregated or any managed artifact still relies on their coordinates.
- A destination repository's existence or name is not evidence of an accepted transfer; inspect its source tree, POMs, tests, CI, releases and consumers.
- Preserve Communication and Analytics source until source/test parity, independent clean builds, CI, publication, API compatibility and consumer migration are verified.
- Before deleting Common, enumerate every module and BOM entry, search all accessible consumers, inspect Maven parent/BOM imports and run a full-repository reactor/dependency audit. Record limitations where external/private consumers cannot be inspected.
- Do not claim Common is removable merely because its contents are business capabilities; migrate and re-home each capability first, then remove only the empty aggregator/scaffolding in a separate reviewed change.

## Runtime tenant work execution

For background work that crosses tenant boundaries, read [Runtime Tenant Work Dispatch — M1 Execution Boundary](docs/architecture/RUNTIME-TENANT-WORK-DISPATCH-M1.md) and [Runtime Tenant Work Discovery — M2 Bounded Source Contract](docs/architecture/RUNTIME-TENANT-WORK-DISCOVERY-M2.md). A discovered tenant work candidate is not authorization. Only trusted, explicitly registered workload-owned sources may return bounded pages; never scan TenantRepository or enumerate tenants to discover capability work. The trusted host must revalidate eligibility and authorization, open an isolated tenant execution scope, and keep it valid through asynchronous completion. Do not use a tenant UUID alone or a pooled-thread ThreadLocal as the execution security boundary. Capability-owned leases, idempotency and retry policies remain authoritative.


## Event delivery and topology

- Read [Event Delivery Topology](docs/architecture/EVENT-DELIVERY-TOPOLOGY.md) and [Event Foundation README](core/event/README.md) before changing event contracts, adapters, or deployment composition.
- Domain and application code must depend on transport-neutral Event domain/SPI contracts. Do not introduce Kafka, broker, HTTP, CDI messaging, or vendor SDK dependencies into Event domain or capability domain modules.
- Standalone and modular-monolith hosts use one shared `InMemoryEventBusAdapter` instance for both `EventPublisherPort` and `EventSubscriberPort`; use `DualModeEventFactory.createInMemoryPorts()` or explicitly compose the same adapter instance. Never create separate local publisher and subscriber instances.
- In-memory delivery is process-local and non-durable. Do not claim outbox durability, replay, crash recovery, cross-process delivery, or exactly-once effects. Handler failures must propagate; do not swallow them as successful publication.
- Microservices require explicitly configured publisher and subscriber transport adapters, a versioned serializer/registry, tenant-aware routing, bounded retry/dead-letter policy, and observability. Missing distributed adapters must fail closed; never silently fall back to local delivery.
- If a business mutation and event must be atomic, use the durable outbox with the same transaction/connection. Consumers must use inbox/idempotency boundaries appropriate to at-least-once delivery. Do not change persisted event wire formats without a compatibility reader and migration plan.
