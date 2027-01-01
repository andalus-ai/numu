# Numou Core and Common Consolidation Audit — 2027-01-01

- **Repository:** `andalus-ai/numu`
- **Baseline:** live default branch `main`, inspected 2027-01-01
- **Decision:** keep `numu` as the canonical Numou Foundation/Core repository; reduce Common to a temporary migration boundary and remove it only after verified transfers.
- **Scope:** repository tree, Maven aggregators/BOMs, Common source modules, current Analytics and Messaging destination repositories, and existing ownership guardrails.
- **Verification boundary:** GitHub source/tree inspection only. No local checkout, Maven build, unit/integration test, dependency resolution, artifact publication, or runtime test was performed.

## 1. Executive decision

The repository already has a meaningful Core structure: Foundation, Tenancy, Event, Reliability, Integration, Observability, Cache, Plugin, Runtime, Workflow, Scope, Planning, Aggregate and Application Platform. The problem is not that everything is in the wrong place. The problem is that the repository still has an inconsistent `common/` area, orphaned nested reactors, historical capability entries in the Core BOM, and architecture documentation that is not always synchronized with the live repository state.

**Do not perform a mass deletion.** There are currently 966 Java files and 166 Java test files in the repository tree. A class is not garbage merely because it is small, old-looking, or currently has no obvious consumer. Removal requires evidence from source, tests, dependency graphs, API contracts and consumer searches.

The target ownership model is:

| Area | Canonical responsibility | Keep in `numu`? |
|---|---|---|
| Foundation | Neutral domain primitives, platform contracts, shared kernel and testing support | Yes |
| Core platform | Tenancy, capability composition/discovery, runtime, event/reliability, integration and observability foundations | Yes |
| Technical adapters | Reusable platform adapters with explicit optional dependencies | Yes, when platform-wide |
| Business capabilities | Analytics, Messaging, Communication/Notification, Scheduling and other domain capabilities | No, except temporary migration source |
| Product/application policy | Industry or product-specific workflows and domain rules | No |

The Core BOM may provide version alignment for externally owned artifacts where compatibility requires it. That does not make those capabilities Core-owned and must not create runtime dependencies on all capabilities.

## 2. Live repository baseline

The recursive tree inspected on 2027-01-01 contains 2,610 tree entries, 966 Java files, 166 Java test files and 80 Maven POM files. The repository has no root-level Maven POM. The principal platform reactor is `core/pom.xml`; Common is a separate reactor at `common/pom.xml`. The optional Application Platform reactor remains separate from the base Core reactor.

Core's declared modules are:
- shared parent and Core BOM;
- Foundation;
- Ecosystem;
- Event;
- Integration;
- Observability;
- Reliability;
- Cache;
- Plugin;
- Runtime and Quarkus runtime integration;
- Workflow;
- Scope;
- Planning;
- Aggregate;
- canonical Tenancy.

This is a sound high-level direction. The next Core audit must validate whether every module has a unique responsibility and real consumers, and whether each abstraction is actually needed. Do not merge modules just to reduce directory count; do not preserve modules that are only empty wrappers, duplicate contracts, or unused scaffolding.

## 3. Common directory inventory and disposition

### 3.1 `common/analytics` — business capability; source migration required

Current source:
- `numou-analytics` aggregator and `numou-analytics-domain` artifact.
- Nine production Java classes: Dashboard, KPIDefinition, ReportDefinition, three identifiers and three value objects.
- No visible tests, application layer, SPI, persistence, query execution, ingestion, reporting runtime or dedicated CI in this source tree.
- Current GAV: `tech.kayys.numou:numou-analytics-domain:0.1.0-SNAPSHOT`.
- Included by Common reactor and managed by Common BOM.

Destination evidence:
- `andalus-ai/numou-analytic` is no longer empty. Its live tree has a Maven reactor with `analytic-domain`, `analytic-application`, and `analytic-adapter-memory`, a Maven workflow, architecture docs, and domain/application tests.
- Destination architecture explicitly owns report/dashboard definitions and metric lifecycle infrastructure, while source capabilities own business metric meaning and formulas.
- Destination currently has no durable analytical store, production query adapter, production authorization connector, or complete report execution stack; its README explicitly records those limits.

Decision:
- The destination is now the canonical Analytics capability direction, and the old Common Analytics code is overlapping legacy source—not a reason to retain a second Analytics owner.
- Do not simply delete the nine classes or copy them blindly. First reconcile each model against the destination's versioned contracts. Dashboard widget fields such as free-form query, dimensions, metrics, filters and layout must not be carried forward as executable SQL or trusted authorization. KPI formula semantics must remain domain-owned; Analytics may own registration/execution descriptors. Report definition metadata should be transferred only where it fits the destination's neutral reporting contract.
- Port compatible concepts and tests into `numou-analytic` through a dedicated migration PR, with explicit source-to-destination mapping and compatibility notes. Then migrate any known consumers.
- Once parity, independent clean build, CI, publication and consumer migration are verified, remove `common/analytics`, its Common reactor entry and Common BOM entry in a separate cleanup PR.

**Status:** destination exists with real source and CI, but source parity and consumer migration are not yet established by this audit. Do not call the legacy source migrated or delete it yet.

### 3.2 `common/numou-communication` — legacy overlap with existing `numou-notification`; reconcile and retire after migration

Current source:
- One domain artifact, `tech.kayys.numou:numou-communication-domain:0.1.0-SNAPSHOT`.
- Ten production Java files, no visible test sources, no application/SPI/provider adapter/persistence/API or dedicated CI.
- Models include Message, Notification and Template plus identifiers and message/channel/status/priority value objects.
- The current Message aggregate mixes outbound email-like recipient fields, content/template data, provider-delivery lifecycle, open/click tracking and tenant/user fields. It is not a clean durable conversation/message model.

Destination evidence:
- `andalus-ai/numou-notification` already exists and is the canonical Notification capability. Its live tree contains a Maven reactor with domain, application, JDBC persistence, HTTP provider, Quarkus, Numou Security and optional Social Graph adapters, plus domain/application/persistence/provider/security tests and an integration workflow.
- Notification owns recipient-facing notification intent, persistent inbox, recipient resolution, channel routing, templates/preferences, device endpoint metadata, delivery attempts and operational replay. Its architecture explicitly excludes conversations/message history, business event ownership, identity, tenant lifecycle, authorization policy and provider credentials.
- `andalus-ai/numou-messaging` is a separate capability for durable conversations, participants, message history, revisions, reactions, read cursors and attachment references. It explicitly excludes notification inbox/preferences and provider delivery.
- The `numou-notification` README documents optional Messaging integration through a dedicated public contract. Notification and Messaging must remain separate; no generic `numou-communication` capability should be invented.

Decision:
- Respect the existing catalog and ownership matrix: `numou-notification` is the canonical Notification owner; `numou-messaging` is the separate durable conversation owner.
- Reconcile the legacy `common/numou-communication` classes against Notification's actual domain/application contracts. Do not create another Communication repository or a second Notification model.
- The legacy `Message` class must be classified by semantics: if it represents recipient-facing notification content/delivery, migrate the compatible behavior to Notification; if it represents durable conversation history, it belongs to Messaging only after matching Messaging's contracts. Do not transfer the mixed aggregate unchanged.
- Compare Template, Notification, delivery status, channel and priority types with Notification's implemented contracts. Preserve useful behavior and compatibility only where it is not already implemented; remove duplicates after consumer migration.
- Keep provider routing, delivery attempts, retries and receipts in Notification adapters/application ports. Generic event transport/outbox remains Core Event/Reliability.
- Add/retain tests for lifecycle transitions, tenant/recipient authorization, token secrecy, delivery idempotency and retry/lease behavior.

**Status:** canonical destination exists and contains substantive implementation. Source parity, dependency/consumer migration and build verification against the current target commit remain outstanding. Retain legacy source until migration evidence is complete; then remove its Common reactor/BOM entries.

### 3.3 `common/quantity` — shared measurement primitive candidate; not a business capability

Current source:
- Separate nested reactor and BOM, outside `common/pom.xml`.
- `Quantity`, `UnitOfMeasure`, `QuantitySchedule` and `QuantityScheduleLine`; two visible domain test classes.
- `Quantity` is a non-negative BigDecimal plus explicit unit and supports same-unit addition and scalar multiplication. No conversion registry or dimension model is visible in the inspected class.

Decision:
- Do not move the entire module into Core Foundation as-is. Quantity schedules are scheduling/planning concepts, not universal Foundation primitives.
- Audit all usages and invariants. If `Quantity` and a minimal unit/dimension contract are genuinely used across independent domains, extract only those stable, neutral primitives into a focused Foundation quantity submodule (or a dedicated shared quantity artifact if dependency/release isolation is justified).
- Keep quantity schedules with the capability that owns the schedule lifecycle, or in a dedicated scheduling/planning capability where they are truly resource-neutral.
- Do not add unit conversion, currencies, dimensions or universal measurement registries without concrete domain requirements and compatibility rules.
- `numou-quantity` currently exists but is empty. It is not an accepted destination.

**Status:** keep source and separate reactor; audit consumers before any move. This is not a Common reactor child and should not be conflated with Common removal.

### 3.4 `common/scheduling` — independent business capability; not Foundation

Current source:
- Five-module hexagonal-style reactor: domain, SPI, application, adapter and BOM.
- Resource-agnostic concepts include work patterns, schedules, shifts and resource availability.
- Visible tests cover domain and in-memory adapter behavior. The adapter shown is in-memory; production persistence and independent publication/CI are not established by this source inventory.
- It is not included by `common/pom.xml`.

Destination evidence:
- No `numou-scheduling` repository was found.
- Workforce architecture treats canonical scheduling as external and consumes it through public contracts; Workforce should not absorb the resource-agnostic scheduling lifecycle.

Decision:
- Keep Scheduling as a distinct business capability, not in Core Foundation and not inside Workforce.
- Preserve the existing domain/SPI/application/adapter boundaries. Do not collapse them into a single module.
- Add production persistence only when a real host/use case requires it; keep the in-memory adapter for deterministic tests.
- Establish a canonical `numou-scheduling` repository or an explicitly assigned capability owner before extraction. Require independent build, CI, publication and consumer migration.

**Status:** preserve in source; no destination exists. Not a Common reactor child.

### 3.5 `common/agent-integration/numou-agent-integration-application` — misplaced platform integration; orphaned reactor

Current source:
- One standalone POM not included in `common/pom.xml` or `core/pom.xml`.
- Application contracts/use cases for agent tool discovery, description, capability-aware catalog selection and tool authorization.
- Four visible unit tests.
- Its parent relative path currently resolves to `../../../core/parent/pom.xml`, which is structurally consistent with its current nested path. No source move should be inferred from the folder name alone.

Decision:
- This is not a generic Common business capability. It is an integration boundary between Numou capability discovery/authorization and an agent runtime.
- Keep it out of Foundation domain. Evaluate whether its stable capability-discovery contracts belong in Core Integration/Application Platform and whether Andalus-specific protocol/runtime adapters belong in `numou-ai` or the Andalus integration layer.
- Preserve the application ports and tests until that ownership and consumer graph is proven. Do not aggregate it into Core merely to make the tree look tidy.
- Resolve the orphaned build status: either establish a documented standalone reactor/build and CI, or move it through a verified ownership PR. A source tree with a POM but no declared reactor/CI is not a healthy module.

**Status:** orphaned/unverified; no deletion or relocation until owner and consumer evidence are known.

## 4. Messaging, Analytics and Communication are different boundaries

Do not collapse these into one generic `common` module:

| Capability | Owns | Does not own |
|---|---|---|
| Numou Analytic | Analytical ingestion, governed projections/metrics/queries, reports and dashboards | Operational facts, business metric meaning, event transport, chart rendering |
| Numou Messaging | Durable conversations, participants, message history, read cursors and message-level receipts | Push/email/SMS provider delivery, notification inbox/preferences |
| Notification/Communication | Notification intent/inbox, recipient preferences and channel delivery orchestration | Durable conversation lifecycle, generic event transport |
| Numou Event/Reliability (Core) | Event contracts/transport integration, outbox/inbox and delivery reliability primitives | Business notifications or conversation semantics |

This separation prevents two common forms of duplication: treating an outbound email as a conversation message, and treating an analytical report/dashboard definition as a generic Foundation model.

## 5. Core cleanup and code-quality audit rules

Apply these rules to every Core module and class before removal or consolidation:

1. **One canonical owner:** every public concept, contract, Maven GAV and schema has one owner. Do not keep shadow implementations in Core and capability repositories.
2. **No empty architecture theatre:** remove empty packages, placeholder interfaces, TODO-only classes, no-op adapters, fake implementations and unused wrappers unless they are a deliberate documented extension point with a real consumer.
3. **No duplicate abstractions:** compare types by semantics and invariants, not class names. Consolidate only when lifecycle, transaction semantics, tenant behavior and compatibility are identical.
4. **No pass-through wrappers:** do not retain classes that only rename/delegate another class without enforcing a boundary, policy or stable API.
5. **Ports must be used:** every port needs a real application use case and at least one meaningful adapter or an explicit external implementation contract. Avoid speculative ports.
6. **Domain purity:** no framework, database, broker, cloud SDK, HTTP or provider types in domain modules.
7. **Tenant safety:** tenant and actor identifiers are context, not proof of authorization. Enforce tenant isolation at application and persistence boundaries.
8. **Reliability semantics:** idempotency, transaction ownership, outbox/inbox, retries and audit must be explicit; avoid duplicate reliability frameworks.
9. **Tests prove invariants:** remove tests that only assert constructors/getters or mirror implementation without behavioral value; add tests for transitions, concurrency, tenant isolation, compatibility and failure behavior.
10. **Dependency hygiene:** remove unused dependencies and stale BOM entries only after checking resolved usage, published consumers and compatibility.
11. **Build ownership:** every reactor must have a reproducible command, CI, test coverage and release/publication policy. No orphan POMs.
12. **Documentation accuracy:** status must distinguish planned, implemented, tested, published and production-ready. Do not use milestone documents as substitutes for current source truth.

## 6. Recommended consolidation sequence

### M0 — establish an auditable baseline
- Keep Core as the canonical Foundation/Platform repository.
- Add this audit as the current Common ownership snapshot.
- Reconcile stale documentation and inventory all POMs, GAVs, BOM entries, package roots, Java classes, test classes and CI workflows.
- Generate effective POMs and a resolved dependency graph in a full checkout.

### M1 — Analytics source reconciliation
- Map the nine legacy Analytics classes to `numou-analytic` contracts.
- Add missing invariant tests and transfer only compatible concepts.
- Migrate consumers and publish the destination artifacts.
- Remove old Common Analytics source/reactor/BOM entries only after verified parity.

### M2 — Communication/Messaging boundary
- Decide Notification/Communication repository ownership separately from Messaging.
- Split legacy outbound Message/Notification/Template responsibilities by lifecycle.
- Implement the Messaging repository from its own conversation model; do not import the legacy outbound-delivery aggregate wholesale.
- Verify delivery/idempotency/security tests and migrate consumers before removing legacy Communication source.

### M3 — Quantity and Scheduling ownership
- Inventory all usages of Quantity, UnitOfMeasure and QuantitySchedule.
- Promote only truly universal measurement primitives to Foundation, if evidence supports it.
- Keep scheduling lifecycle in its own capability and establish its repository/build/CI.
- Do not move schedules into Workforce or Foundation.

### M4 — Agent integration
- Identify actual consumers and runtime owner.
- Decide the split between Core Integration contracts and Andalus/Numou AI adapters.
- Restore a reproducible standalone build or perform a verified move.

### M5 — Core class/module cleanup
- Run duplicate type and dependency analysis across all Core modules.
- Remove dead wrappers, unused abstractions and stale dependencies in small PRs.
- Keep a removal ledger with source path, evidence, consumer impact, replacement and tests.
- Validate each affected reactor and full repository architecture checks.

### M6 — Common retirement
- Remove `common/pom.xml` and `common/bom` only after Analytics and Communication have been migrated and all artifact consumers have moved.
- Keep independent `common/quantity`, `common/scheduling` or agent-integration source only until each has a verified destination or an explicit new canonical owner.
- Re-run full Maven reactor, BOM, dependency, architecture and consumer audits after every transfer.

## 7. Acceptance criteria

The consolidation is complete only when:
- every module has one documented owner and a real responsibility;
- every source package is either aggregated in a supported reactor or intentionally documented as a standalone module;
- no duplicate public contracts or shadow domain models remain;
- all BOM coordinates resolve to maintained artifacts and are used intentionally;
- no stale/unpublished coordinates remain without a compatibility reason;
- all extracted repositories have source/test parity, independent CI, clean builds and published artifacts;
- internal and known external consumers use canonical contracts;
- architecture tests enforce module dependency direction and domain purity;
- all deletion candidates have evidence and a replacement or explicit deprecation decision;
- CI results are green for the exact commits being reported.

## 8. Limitations and next evidence

This audit does not claim that classes are unused: GitHub code-search indexing and accessible repository coverage are incomplete. It does not establish Maven effective dependencies, compile/test status, artifact publication, release compatibility or external consumers. Those require a full checkout and build environment.

The next implementation batch should start with a full static inventory and effective Maven graph, then a dedicated Analytics migration PR. Avoid a broad "cleanup" commit that deletes several modules before their consumers and replacement contracts are verified.


## 9. Initial Core duplicate-name and overlap scan

A filename scan across the 966 Java files found 12 repeated Java basenames. Repeated names are **candidates for semantic review, not proof of duplicate code**. The following are the highest-value pairs/groups to inspect next:

| Candidate | Locations | Initial concern / next check |
|---|---|---|
| `Quantity` | `common/quantity/.../Quantity.java`; `core/foundation/.../valueobject/Quantity.java` | Two different implementations and tests exist. Compare units, dimensional semantics, sign/scale rules, arithmetic and consumers. Select one canonical shared value contract only after compatibility analysis. |
| `ApplicationPluginContextFactory` and `DefaultApplicationPluginContextFactory` | `core/application-platform/application-platform-application/.../installation/`; `core/plugin/.../application/runtime/` | Similar plugin-context construction across optional Application Platform and Core Plugin. Compare lifecycle, dependencies and consumers; decide whether one is a stable port/adapter or duplicated orchestration. |
| `Capability` | `core/ecosystem/.../model/Capability.java`; `core/plugin/.../api/Capability.java` | Likely different meanings: ecosystem/business capability descriptor versus runtime plugin capability contract. Verify that names and serialized shapes do not cause accidental conflation; rename only if ambiguity is real. |
| `EventTypeRegistry` | Kafka adapter and Reliability JSON adapter | Compare registry purpose, serialization identity, schema/version behavior and ownership. Avoid coupling event transport to reliability serialization or maintaining two incompatible registries. |
| `CausationId`, `CorrelationId` | Event domain identifiers and Foundation application context | Strong candidate for a canonical cross-cutting context identifier contract. Compare validation, serialization, nullability and dependency direction. Event should consume Foundation context where semantics match; do not retain parallel value types without a boundary reason. |
| `ApplicationRuntimeException` | Foundation application, Plugin and Runtime | Three types with the same name. Compare public error semantics and exception translation. Consolidate only if they represent the same stable platform failure contract; plugin/runtime-specific errors may remain specialized. |
| `ApplicationRuntimeState` | Foundation application and Runtime | Compare lifecycle state model and consumers; likely a boundary duplication candidate. |
| `Validatable` | Foundation application and Foundation kernel | Similar validation contracts exist in two layers. Determine whether the application abstraction can depend on kernel or whether one interface is misplaced. Avoid cyclic dependency or two competing validation protocols. |
| `GamelanWorkflowEngineAdapterTest` | Two packages under Core Workflow | Inspect whether one test is legacy/overlapping or whether they cover different adapters. Consolidate duplicate coverage, not distinct behavior. |

The scan found no zero-byte Java source files and no Java files of 100 bytes or less. This is only a basic tree-level check; it cannot identify unused classes, dead branches, unreachable methods, duplicate behavior under different names, or unused dependencies.

### Required next class-level audit

For each candidate:
1. Read both complete source files and their tests.
2. Search imports, constructor injection, service-loader registrations, CDI producers, reflection/configuration references, serialization names and Maven dependencies.
3. Compare invariants and public compatibility—not just signatures.
4. Identify the canonical owner and any migration/deprecation requirement.
5. Add or adapt tests before removing the old type.
6. Run the narrowest reactor, architecture checks and downstream consumer builds.

Do not delete any candidate based solely on this basename scan.


## 10. Catalog correction — existing Notification capability

The initial version of this audit incorrectly treated Notification ownership as undecided and did not account for the existing `numou-notification` repository. That was an audit error. The repository was inspected directly and is an implemented Maven capability, not a proposed future repository.

- Canonical Notification owner: [andalus-ai/numou-notification](https://github.com/andalus-ai/numou-notification).
- Canonical Messaging owner: [andalus-ai/numou-messaging](https://github.com/andalus-ai/numou-messaging).
- Notification owns recipient-facing inbox and delivery orchestration; Messaging owns durable conversations and message history.
- The catalog now registers `numou-notification`; the Domain Capability Matrix now assigns both capabilities explicitly.
- The catalog's previous JSON syntax defect (missing comma in the Opportunity entry) was corrected as part of the registration change. Catalog validation still needs to be run in the repository's supported Python environment.

This correction supersedes the earlier Section 3.2 destination-unknown wording. Do not create or retain a duplicate generic Communication capability in Core.


## 11. Core runtime and validation contract review

A source-level comparison was performed for the repeated runtime and validation types. This is a semantic review of the current source files, not a repository-wide usage proof; GitHub code search returned no usable reference matches, so no type is declared unused or safe to delete.

### 11.1 Runtime exceptions

| Type | Observed contract | Disposition |
|---|---|---|
| `foundation.application.runtime.ApplicationRuntimeException` | General lifecycle/execution exception with message and cause constructors. | Retain as the Foundation application-layer general exception unless a canonical platform error hierarchy is already adopted by its consumers. |
| `plugin.application.runtime.ApplicationRuntimeException` | Plugin-composition exception with an optional `providerId` and cause. | Keep plugin-specific context. If a common exception base is introduced, preserve provider identity and translate at the plugin boundary rather than flattening it. |
| `runtime.ApplicationRuntimeException` | Runtime-host composition/start/stop exception with message and cause. | Keep runtime-host ownership. Consider a shared base only if consumers demonstrably need a common catch contract; do not collapse package-level errors by basename. |

**Finding:** these classes share a name but do not currently expose the same contract. The Plugin exception carries provider attribution, and the three types sit in different architectural layers. A blind merge would lose useful context or introduce undesirable dependencies. The right future improvement is a documented error taxonomy and explicit translation rules at layer boundaries, not a same-name deletion.

### 11.2 Runtime lifecycle states

- Foundation application state models a detailed lifecycle: `NEW`, `CONFIGURING`, `VALIDATING`, `STARTING`, `RUNNING`, `STOPPING`, `STOPPED`, `FAILED`.
- Runtime host state models the externally observable host lifecycle: `NEW`, `STARTING`, `RUNNING`, `STOPPING`, `STOPPED`, `FAILED`.

**Finding:** the Foundation state includes configuration and validation phases absent from the host-level state. These can be distinct state machines, but their relationship is currently not made explicit by the type names or documentation. Retain both for now; document which state machine owns transitions, whether one projects onto the other, and prohibit independent contradictory lifecycle authorities. A future rename such as `ApplicationCompositionState` versus `RuntimeHostState` should be considered only after consumer and serialized-value compatibility checks.

### 11.3 Validation contracts

The Foundation kernel and Foundation application layers each define a `Validatable` interface with the same single `validate()` method. Their comments differ slightly, but the signatures are identical.

**Finding:** this is the strongest exact-contract duplication in this review. The kernel contract is the lower-level candidate for canonical ownership because it can be depended on by the application layer without reversing dependency direction. Recommended target: make the application-layer interface a deprecated compatibility subtype of the kernel interface for one migration window, update consumers to import the kernel contract, then remove the compatibility type only after a full source and downstream usage scan. Before implementing that migration, verify Maven module dependencies and compile all modules that import either interface; the current source-only audit cannot prove that the dependency edge is legal or that external consumers are absent.

### 11.4 Plugin context factories

The Core Plugin `ApplicationPluginContextFactory` is a functional host extension point with `create(CapabilityProvider, NumouPlugin)` and an application-scoping hook `forApplication(String)`. The optional Application Platform has a similarly named factory pair under an installation package.

**Finding:** names alone do not establish duplication. The Core Plugin factory is a runtime SPI; the Application Platform factory may serve installation/composition lifecycle. Keep both until their complete interfaces, implementations, wiring and module dependencies are compared. If the Application Platform delegates to the Plugin SPI, make that adapter relationship explicit rather than maintaining parallel context-construction logic.

### 11.5 Next implementation gate

No source deletion or API rewrite is justified by this review alone. The next safe code batch is the `Validatable` compatibility migration, gated on:
1. a full checkout and resolved Maven dependency graph;
2. an exhaustive import/implementation/reference scan, including tests, generated sources, CDI and reflection/configuration;
3. a compatibility decision for external consumers;
4. a branch-level migration with focused tests and all affected reactor builds.

The runtime exception and state pairs remain separate pending explicit lifecycle/error-taxonomy documentation and consumer evidence.


### 11.6 Plugin context factory ownership — implementation comparison

The complete factory contracts and default implementations were compared:

- Core Plugin factory creates a context for a selected `CapabilityProvider` and `NumouPlugin`. Its default implementation manages runtime properties, typed host services, application-scoped factory instances, and per-plugin context attributes.
- Application Platform factory creates an installation context using `TenantId`, installation UUID, application ID, provider and correlation ID. Its default implementation injects installation/capability/tenant metadata into a fresh `DefaultPluginContext`.

The Application Platform module explicitly depends on `numou-plugin`, while the Core Plugin module is part of the Core reactor and depends on Foundation Kernel. This is consistent with Application Platform being a higher-level installation adapter over the plugin runtime, not evidence that the two factories are interchangeable.

**Disposition:** retain both interfaces. The Application Platform factory owns installation/tenant context assembly; the Plugin factory owns runtime plugin context provisioning and shared host services. A future integration should make delegation explicit where required, but should not force the installation-specific signature into the lower-level Plugin SPI. The Application Platform default currently creates `DefaultPluginContext` directly; assess whether it should delegate to a configured Plugin factory when host services/properties must be shared, while preserving installation metadata and tenant isolation. That change requires tests proving that service sharing does not cross tenant or application boundaries.

The Application Platform default implementation also has an unused `java.util.Map` import. This is a minor cleanup candidate, not a reason to alter the factory boundary.


## 12. Quantity model overlap — semantic review and ownership decision

The Core Foundation and standalone Common Quantity sources were compared, including their Maven descriptors and visible unit tests.

### 12.1 The two quantity value objects are not behaviorally identical

- Foundation `Quantity` uses Foundation `Unit`, implements the shared `ValueObject` contract, and supports non-negative construction, same-unit addition, subtraction with underflow rejection, and multiplication by a non-negative factor.
- Common `Quantity` uses its own `UnitOfMeasure`, supports construction, same-unit addition and multiplication, but does not implement the Foundation `ValueObject` contract or subtraction.
- Foundation `Unit` trims surrounding whitespace and preserves the unit code's case.
- Common `UnitOfMeasure` trims and lowercases every unit code.

That last difference is material: unit symbols and codes can be case-sensitive (for example, SI symbols such as `mW` and `MW` are not interchangeable). Unconditionally lowercasing codes can silently conflate distinct units. Do not copy this normalization behavior into Foundation.

### 12.2 Quantity Schedule is a separate capability concern

Common also contains `QuantitySchedule` and `QuantityScheduleLine`: immutable ordered schedule rows, line identity/code/position uniqueness, breakdown-node references, and exact-unit totals. These are not Foundation kernel/domain primitives and should not be moved into the Foundation module merely to eliminate the duplicate `Quantity` class.

Commercial rates, currency, revisions and approvals are already deliberately excluded from the schedule model and should remain in their owning business capabilities.

### 12.3 Recommended canonical boundary

1. Keep the generic `Quantity` and `Unit` value-object contract in Foundation as the shared primitive.
2. Keep `QuantitySchedule` and `QuantityScheduleLine` in the dedicated Quantity capability (not Foundation).
3. Migrate the Quantity capability to consume Foundation's `Quantity` and `Unit` rather than maintaining a second public value model. This requires a compatibility adapter/deprecation window for `UnitOfMeasure` and the old `Quantity` API if external consumers exist.
4. Preserve unit-code case. Normalize only whitespace unless a separately versioned unit registry defines canonical aliases and their case semantics.
5. Add tests for case-sensitive codes, whitespace handling, arithmetic parity, schedule aggregation, and migration compatibility before removing legacy types.

### 12.4 Current evidence and limitations

The standalone Common Quantity reactor contains its own BOM and domain artifact and is not included as a module of the Common root reactor. Foundation Domain has no runtime dependency on the Common Quantity artifact. The visible tests cover basic arithmetic, lowercasing, and schedule-line construction, but do not establish downstream usage or published artifact compatibility.

GitHub code search returned no usable reference results for a complete consumer scan. Therefore this review does not authorize deleting either public type yet. Before implementation, enumerate imports and artifact consumers across all accessible repositories, inspect the published versions and compatibility policy, then perform the adapter migration in a dedicated PR. Build both reactors and downstream consumers before removing deprecated types.



## 13. Causation and correlation identifier overlap — layer-boundary review

The Event domain and Foundation Application currently define separate `CausationId` and `CorrelationId` records. The four source files were compared with `DomainId`, `EventId`, `ExecutionContext`, `EventMetadata`, and the Foundation adapter's `CorrelationContext`.

### 13.1 Shared invariant, different convenience behavior

All four records wrap a non-null, non-blank String and expose `of(String)`. The Event records additionally implement `Serializable`. Event `CorrelationId` explicitly preserves externally supplied identifiers (for example, partner or HTTP correlation headers), while both Foundation records offer UUID generation. Event `CausationId` additionally has `ofEvent(EventId)`, which is event-domain convenience behavior rather than a general identifier invariant.

The different helper methods do not justify four independent value types. They do, however, mean that deleting one pair without a compatibility plan would break source and potentially serialized compatibility.

### 13.2 The dependency direction is the decisive constraint

- `numou-event-domain` depends on the Foundation artifact and documents a dependency on Foundation, not on Foundation Application.
- Foundation Application owns `ExecutionContext`, which uses its own identifier types.
- Event `EventMetadata` uses the Event-package identifiers, including event-specific `ofEvent(EventId)` behavior.
- Foundation Adapter's `CorrelationContext` stores a raw String in request/thread context; it is an adapter bridge, not a competing value-object owner.

Moving Event types into Foundation Application would reverse the desired dependency direction and make the transport-neutral Event domain depend on an application orchestration layer. That is not acceptable.

### 13.3 Recommended canonical ownership

Make `CausationId` and `CorrelationId` canonical cross-cutting identifier value objects in Foundation Domain (the same low-level layer that owns `DomainId`). Both Foundation Application and Event Domain can then depend inward on the same types without a cycle.

The migration should:
1. Add the canonical records under `foundation.domain.identifier`, preserving non-null/non-blank validation and external string values exactly.
2. Decide and document Java serialization compatibility deliberately; the Event records currently implement `Serializable`, so the canonical records should preserve that capability if event metadata/envelopes are expected to be serializable by supported consumers.
3. Keep UUID generation as an explicit convenience only where semantically valid. Correlation IDs may be generated at request ingress; a causation ID should normally identify an actual parent command/event, not be fabricated merely because a correlation ID exists.
4. Move `ofEvent(EventId)` out of Foundation and into Event-owned mapping code, because Foundation must not depend on Event's `EventId`.
5. Migrate `ExecutionContext` and `EventMetadata` to the canonical Foundation Domain types. Preserve the external API with deprecated compatibility wrappers/adapters for a defined migration window if callers exist.
6. Add tests for null/blank rejection, exact preservation of external IDs, serialization, EventId-to-causation mapping, and propagation across ExecutionContext/EventMetadata.
7. Remove the old application/event wrappers only after exhaustive source, generated-code, reflection, serialization and downstream artifact consumer scans.

### 13.4 Additional correctness issue in ExecutionContext

The current `ExecutionContext` constructor defaults a missing `causationId` to the `correlationId` value. These identifiers answer different questions: correlation identifies the business journey, while causation identifies the immediate command/event that produced the current operation. Treating them as interchangeable can create misleading causal chains.

Do not preserve this fallback in the canonical migration. A missing causation identifier should remain absent unless the caller can identify the actual cause. Add an explicit test that a context with correlation but no known cause does not invent a causation link. Review downstream assumptions before changing this behavior because it may alter observable metadata.

### 13.5 Evidence and limitations

The Event Domain POM depends on Foundation, and Foundation Application depends on Foundation plus Mutiny; the inspected dependency descriptors support Foundation Domain as the shared lower-level location. The source comparison also confirms the Event-specific `ofEvent(EventId)` helper and the ExecutionContext correlation-to-causation fallback.

GitHub code search returned no usable reference results. The repository tree and selected source files are therefore not a complete consumer scan. No source type is deleted or rewritten in this documentation-only step. Before implementation, inspect all imports and public artifact consumers, verify the actual Maven reactor/dependency graph, and run the affected Foundation and Event reactor builds plus downstream consumers.


### 13.6 Downstream consumer spot-check — Identity and Finance

The proposed Foundation Domain ownership was checked against two real downstream repositories. This is a targeted consumer spot-check, not an exhaustive scan of every Java source or every published artifact.

**Numou Identity**
- The Identity Domain POM depends on `numou-foundation`; Identity Application depends on `numou-foundation-application`. The five Identity POMs were checked and none declares `numou-event*` or `numou-reliability*`.
- `UserRegistered` and `UserActivated` implement Foundation's `DomainEvent`, carrying a UUID event ID, occurrence time and event type. They do not currently carry typed correlation/causation identifiers.
- `RegisterUserCommandHandler` publishes `user.pullDomainEvents()` through Foundation Application's `EventPublisher`.
- The Identity `KafkaEventPublisher` serializes each raw domain event with Jackson and sends it to the `identity-events` channel. It does not construct the Core Event `EventEnvelope` or use the Core Event serializer/registry. Its source comment explicitly says this is direct publishing, not a transactional outbox implementation. An `IdentityOutboxPort` exists, but the inspected handler path does not use it.

**Numou Finance**
- Accounting Domain depends on `numou-foundation`; Accounting Application depends on Foundation Application; Accounting Adapter depends on Foundation Adapter. The inspected Accounting, Syirkah and Subscription adapter POMs do not declare `numou-event*` dependencies.
- Accounting's `AccountingEvent` extends Foundation `DomainEvent` and adds `String correlationId()` and `String causationId()`. Concrete `JournalEntryCreated` and `JournalEntryPosted` records retain those IDs as raw strings, rather than the Event or Foundation Application identifier records.
- Accounting's `OutboxEvent` stores `eventType` and serialized `payload` as strings; its PostgreSQL repository persists those fields directly. The inspected path does not use `EventEnvelope` or either EventTypeRegistry.
- Syirkah events implement Foundation `DomainEvent`; its JDBC outbox publisher serializes record components into JSON on the unit-of-work connection. The inspected Syirkah publisher port is a separate Foundation-domain-event abstraction, not the Core Event `EventPublisherPort`.

**Migration consequence:** Foundation Domain remains the correct shared home for the typed identifiers because both downstream repositories already depend on Foundation and neither needs Foundation Application to own the identifiers. However, the change must not assume downstream event adoption is complete. Identity currently has no typed correlation/causation fields in the inspected event records; Accounting exposes raw strings. Introduce typed values at the domain/API boundary with explicit string conversion and wire/database compatibility tests. Do not force Identity or Finance to adopt `EventEnvelope` in the same change as the identifier consolidation.

The GitHub code-search endpoint returned incomplete/no usable matches, so this section records only the concrete source and POM paths inspected above. It does not claim a full downstream usage census or certify that no other consumer exists.


## 14. EventTypeRegistry overlap — actual contract and downstream adoption review

The duplicate-name candidate was inspected alongside both serializers, the reliability CDI producer, the Event Kafka adapter, and the Identity/Finance downstream examples.

### 14.1 These registries are not interchangeable today

| Concern | Event Kafka adapter registry | Reliability adapter registry |
|---|---|---|
| Type | Interface | Concrete mutable class |
| Lookup | `find(eventType, EventVersion)` | `classFor(eventType)` |
| Version identity | Explicitly part of lookup | Not part of registry key |
| Registration | Application-provided allow-list contract | `register(eventType, class)` |
| Fallback | No fallback in this contract | Optional fallback class; ReliabilityProducer configures `JsonDomainEvent` |
| Unknown type | Serializer rejects unregistered type/version | Fallback may accept any event type as generic JSON |

The Event Kafka registry is a version-aware application-provided allow-list. The Reliability registry is an adapter implementation that also supports the platform's generic JSON event fallback. These are different policies, not merely duplicate class names.

### 14.2 The serializers currently define incompatible wire contracts

Both serializers implement the same `EventSerializerPort`, but their JSON formats differ:

- Event Kafka `JsonEventSerializerAdapter`: `wireFormatVersion`, top-level `eventType`, structured `envelopeVersion`, nested `metadata`, and payload. It resolves by event type plus envelope version, and checks that the deserialized payload's event type and version match the envelope.
- Reliability `JsonEventSerializer`: `specVersion`, flat metadata fields, string `eventVersion`, and payload. It resolves by event type only and supports the generic `JsonDomainEvent` fallback. Its current deserialization path does not perform the same payload event-type/version consistency check after materialization.

These formats are not wire-compatible. Silently replacing one serializer or registry with the other would risk breaking persisted outbox rows and consumers. The Reliability serializer's versioned test event demonstrates why the version distinction matters: a type registered only by eventType can otherwise conceal incompatible versions.

### 14.3 Reliability's actual wiring

`ReliabilityProducer` discovers `BusinessEventTypeRegistration` beans, builds the Reliability registry, registers `JsonDomainEvent` as a fallback, produces `JsonEventSerializer`, and injects it into `JdbcOutboxAppender`. This is a real outbox serialization path, not dead code.

The Event Kafka adapter separately injects its own registry into `JsonEventSerializerAdapter`. Both serializers implement the same Event SPI port, so including both adapter implementations in one CDI application may create ambiguous `EventSerializerPort` injection unless the application explicitly selects/qualifies one. This composition needs a dedicated CDI integration test; source inspection alone does not prove an ambiguity occurs in every deployment.

### 14.4 Downstream adoption is not yet aligned

The inspected Identity publisher serializes Foundation `DomainEvent` objects directly and does not use either registry. The inspected Accounting and Syirkah outbox paths also persist Foundation `DomainEvent` payloads without the Core Event envelope or registries. The inspected downstream POMs do not declare the Core Event adapter dependencies.

Therefore, the new Core Event registry contract is not yet the platform-wide event registration mechanism. Do not treat it as already adopted by Identity or Finance, and do not remove their current event serialization paths as part of a registry refactor.

### 14.5 Recommended target and migration gates

1. Define one canonical version-aware event-type registry contract in the Event SPI/application boundary, not inside a Kafka adapter package.
2. Keep the registry implementation transport-neutral. Require explicit registration of concrete reviewed event classes and exact `eventType + EventVersion` matching.
3. Model generic JSON fallback as an explicit registration/policy for `JsonDomainEvent`; do not silently fall back for arbitrary unknown event types by default.
4. Consolidate on one documented envelope wire format and one serializer implementation. If existing outbox rows already use the Reliability flat format, provide a versioned reader/migration path before changing writers; do not reinterpret stored payloads in place.
5. Add payload identity/version consistency validation to every deserializer.
6. Ensure CDI composition selects exactly one `EventSerializerPort` bean per deployment; add a test with both adapter modules present.
7. Migrate Identity and Finance through explicit Foundation `DomainEvent` to Event `BusinessEvent`/envelope adapters, with transactional outbox and schema compatibility considered separately. Do not make that adoption a prerequisite for the low-level identifier move.
8. Audit the duplicate Kafka publisher implementations in Event and Reliability after the serializer contract is settled; do not collapse them before their retry, ordering, acknowledgement, metadata and operational semantics are compared.

### 14.6 Evidence and limitations

The source comparison covered both registry types, both serializers, `ReliabilityProducer`, the reliability serializer tests, the Event Kafka publisher adapter and tests, selected Identity event/publisher/handler/POM files, and selected Finance event/outbox/publisher/POM files. Identity's five POMs were checked. Finance inspection was targeted to the root, Accounting Domain/Application/Adapter and Syirkah/Subscription adapters; it was not a scan of all 83 Finance POMs or all 1,082 Java sources.

GitHub code search was incomplete and returned no usable reference inventory. No source code, serializer, registry, or downstream consumer was changed in this documentation review. No Maven build, CDI integration test, or downstream build was run. These remain required before implementation.
