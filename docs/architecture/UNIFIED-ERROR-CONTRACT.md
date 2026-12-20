# Unified Error Contract and Capability Catalog Architecture

**Status:** Proposed architecture; M0 source inspection only  
**Owner:** Numou Foundation for shared contracts; individual capabilities for domain catalogs  
**Scope:** Numou Core and all extracted capability repositories  
**Runtime target:** Framework-neutral contract with optional Quarkus 4.x adapters  
**Last reviewed:** 2026-12-19

## 1. Purpose

Establish one stable, machine-readable error contract across Numou capabilities and deployment topologies without centralizing business rules or coupling domain modules to a transport framework.

The contract must work in a modular monolith, standalone capability application, independently deployed service, REST API, asynchronous messaging, workflow execution and generated SDK.

This document defines target architecture and migration guardrails. It does not assert that the proposed modules exist or that all Numou repositories have been audited or migrated.

## 2. Architectural decision direction

Use three ownership levels:

1. **Andalus platform (optional technical infrastructure):** neutral, reusable error SPI and runtime integration primitives, subject to license and compatibility approval. Andalus must not define Numou business errors or depend on Numou.
2. **Numou Foundation:** the Numou-wide framework-neutral contract, shared platform error catalog, catalog registration/validation contract and cross-transport metadata.
3. **Numou capabilities:** domain-specific error codes, meanings, safe message keys and domain invariants. Each capability publishes and versions its own catalog.

Do not make a central enum the source of every capability's business errors. The central registry is a composition/discovery mechanism, not the owner of domain semantics.

## 3. M0 audit observations and limits

### 3.1 Observed Andalus implementation

The inspected andalus-framework/framework/andalus-error-spi source currently contains:

- A fixed ErrorCode enum with categories, numeric HTTP statuses, default messages and a boolean retryable flag.
- ErrorResponse with exception name, message, code, HTTP status, request ID, timestamp and retryability.
- AndalusException carrying an ErrorCode, request ID and timestamp.
- A README describing error codes, structured responses, exceptions and exception mappers.

The inspected implementation is useful evidence of an existing technical foundation, but it is not yet sufficient as the complete Numou contract.

### 3.2 Gaps to resolve

- Fixed enum registration makes independently versioned capability catalogs difficult without editing the shared enum.
- HTTP status is embedded in the error definition, coupling domain classification to one transport.
- A boolean retryable flag cannot express idempotency requirements, retry-after, attempt limits, backoff or terminal conditions.
- ErrorResponse.from(Throwable) currently uses the unexpected throwable's message in its fallback response; public responses must use a safe generic message instead.
- The fallback response has no request ID, so correlation must be guaranteed by the runtime boundary rather than relying on the exception constructor.
- The inspected README describes the SPI but does not establish catalog compatibility, ownership, deprecation or cross-repository governance.
- Search of andalus-ai/numu for the inspected ErrorCode and ErrorResponse symbols returned no matches. This is not proof that no equivalent implementation exists: repository code search can be incomplete and the split repositories have not yet been exhaustively inspected.

### 3.3 Audit boundary

This M0 pass inspected the Numou Core AGENTS.md, README.md and domain ownership matrix, and fetched the above Andalus error SPI source files. It did not inspect every Maven reactor, every split capability repository, every error-related class, dependency tree, CI workflow or runtime response. No build or tests were run. Treat all unverified implementation assumptions as open audit items.

## 4. Canonical contract responsibilities

The shared contract should define the following framework-neutral concepts (names are illustrative; do not create these types until the code audit confirms they are absent):

- ErrorDescriptor: stable code, capability/owner, category, semantic description and message key.
- ErrorCategory: broad machine-readable classification independent of HTTP.
- ErrorCatalog: capability-owned, versioned collection of descriptors.
- ErrorCatalogProvider: registration/discovery SPI.
- NumouError: safe, transport-neutral error identity and metadata.
- NumouException: optional framework-neutral exception carrying a NumouError and cause.
- ErrorContext: correlation/trace references and safe contextual metadata.
- RetryPolicy: retry semantics evaluated by the owning operation, not guessed by a generic mapper.
- ErrorTranslator: adapter-boundary translation from known infrastructure/provider failures to stable public classifications.

Avoid making every error an exception: validation results, batch outcomes and expected domain rejections may be represented as typed results where that better fits the API.

## 5. Code identity and governance

Proposed human-readable format:

NUMOU-{CAPABILITY}-{CATEGORY}-{NNN}

Examples (illustrative only; reserve no identifiers until catalog inventory and ownership approval):

- NUMOU-CORE-VALIDATION-001
- NUMOU-IDENTITY-AUTH-001
- NUMOU-FINANCE-PAYMENT-001
- NUMOU-ACCOUNTING-JOURNAL-001
- NUMOU-COMMERCE-ORDER-001
- NUMOU-LOGISTICS-SHIPMENT-001

Rules:

1. Codes are globally unique within the Numou ecosystem.
2. A published code is immutable in identity and meaning.
3. Never recycle retired codes.
4. A semantic change requires a new code and documented migration.
5. Capability owners maintain their catalogs; Foundation validates composition and uniqueness.
6. HTTP status, localized text and internal Java class names are not part of code identity.
7. Codes must remain stable across in-process and remote deployment topologies.
8. Catalogs declare schema/catalog version and compatibility policy.

Suggested categories include VALIDATION, AUTHENTICATION, AUTHORIZATION, NOT_FOUND, CONFLICT, BUSINESS_RULE, STATE_TRANSITION, POLICY, RATE_LIMIT, DEPENDENCY, INTEGRATION, PERSISTENCE, CONCURRENCY, CONFIGURATION and INTERNAL. Add categories only when they express distinct semantics; do not force every capability into a generic taxonomy that erases domain meaning.

## 6. Transport mappings

### 6.1 HTTP

Use RFC 9457 Problem Details as the HTTP representation, with stable Numou extensions such as:

- code
- category
- capability
- correlationId
- traceId where disclosure is appropriate
- retryable or a documented retry hint
- violations for structured validation details

HTTP status is selected by the REST adapter's mapping policy. A domain error must remain meaningful when no HTTP transport exists. Do not expose stack traces, SQL, provider response bodies, credentials, tokens, internal exception messages or sensitive rejected values.

### 6.2 Messaging and workflow

Use a versioned failure envelope carrying the stable code, category, capability, catalog/schema version, correlation context, occurrence time and safe details. Do not include HTTP-only fields. Preserve original error identity through retries and dead-letter handling; record translation metadata when a consumer maps a remote error.

### 6.3 SDK and UI

Clients branch on stable codes and structured fields, never on localized message text or Java exception names. Message localization is presentation data keyed by error identity. Initial locale coverage may include Indonesian and English, but adding a locale must not change the code.

## 7. Retry, idempotency and financial safety

A retry decision is contextual. A descriptor may state that retry can be considered, but the operation's policy must also evaluate:

- Idempotency key and deduplication state.
- Whether the operation may already have committed.
- Retry-after and bounded attempt count.
- Backoff strategy and jitter.
- Whether the failure is terminal or requires operator action.
- Compensation or reconciliation requirements.

Never blindly retry payment capture, refund, settlement, journal posting, wallet movement or other financial side effects. The owning capability must define idempotency and recovery semantics.

## 8. Proposed module boundaries

The following is a logical decomposition, not a commitment to create all artifacts:

| Responsibility | Proposed owner | Dependency constraint |
|---|---|---|
| Shared error contract | Numou Foundation | JDK/framework neutral |
| Shared platform catalog | Numou Foundation | Depends only on contract |
| Catalog registration/validation | Foundation or developer tooling | No domain implementation dependency |
| Domain catalogs | Owning capability | Depends on contract only |
| Application translation | Owning capability/application layer | Uses ports and stable descriptors |
| REST mapping | Optional Quarkus/REST adapter | Depends inward on contract |
| Messaging mapping | Optional messaging adapter | Depends inward on contract |
| Observability integration | Runtime adapter | No sensitive/high-cardinality labels |
| Test/compatibility kit | Foundation tooling | Reusable across capability repositories |

Do not create a new numou-error-* Maven module family until M0 inventories existing Foundation modules and Maven reactor/BOM ownership. Reuse or extend an existing module when its responsibility and dependency direction match.

## 9. Dependency and licensing gate for Andalus

The inspected Andalus SPI source includes a PolyForm Noncommercial License 1.0.0 notice. Do not add it as a Numou runtime dependency, redistribute it, or assume commercial SaaS usage is permitted until the exact repository license, artifact metadata, commercial rights and compatibility have been reviewed and approved.

If direct reuse is not permitted, Numou may implement a clean-room adapter against a documented neutral contract, subject to legal review and without copying restricted implementation. Keep Andalus optional and avoid reverse dependencies from Andalus to Numou.

## 10. M0 completion criteria and next audit

M0 is complete only when the following evidence is recorded:

- [ ] Enumerate every error/exception/response/mapper/validation/retry implementation in Numou Core and relevant split repositories.
- [ ] Inspect all Maven parent POMs, module POMs, BOMs and dependency graphs for existing shared error artifacts.
- [ ] Identify exact source owners, consumers, public APIs and duplicate implementations.
- [ ] Inspect REST, messaging, workflow and SDK error contracts and existing compatibility commitments.
- [ ] Review Andalus licensing, published coordinates, release status and actual transitive dependencies.
- [ ] Produce a source-to-target reuse/consolidation matrix with evidence and migration risks.
- [ ] Agree the canonical module boundary before creating implementation artifacts.

The next implementation milestone should begin only after this audit establishes the canonical contract location and confirms that it does not duplicate an existing Foundation capability.

## 11. Migration sequence

1. M0: exhaustive source, repository, Maven and licensing audit.
2. M1: approve contract, code governance and catalog schema.
3. M2: implement registry/discovery, uniqueness and compatibility validation.
4. M3: implement REST/Quarkus 4 adapters and safe RFC 9457 responses.
5. M4: implement messaging/workflow failure envelopes and retry semantics.
6. M5: add observability, localization and SDK generation.
7. M6: migrate capability repositories in coherent, independently tested batches.
8. M7: enforce catalog and compatibility gates in CI.

No capability is considered migrated until its code, tests, API/event behavior, documentation, consumers and independent CI have been verified.


## 3.4 Numou source audit — first representative pass (2026-12-19)

The first representative source pass confirms that the current canonicalization decision must start from existing Numou Foundation code, not a new error module. Evidence and limitations are recorded in [UNIFIED-ERROR-CONTRACT-M0-SOURCE-AUDIT.md](UNIFIED-ERROR-CONTRACT-M0-SOURCE-AUDIT.md).

Key findings:

- Foundation Application already provides `ApplicationError`, `ApplicationErrors` and `ApplicationErrorException`; Foundation Domain provides `DomainException`, `BusinessRuleViolation` and `InvalidStateException`; Foundation Adapter provides `ErrorResponse` and `BaseApplicationErrorExceptionMapper`.
- These types are not yet a sufficient unified contract: the shared error contains only code/message, the generic factory can expose a raw throwable message, and the base mapper uses string-suffix heuristics that do not correctly classify all existing generic codes (for example `NOT_FOUND`). The response is documented as RFC 7807 but is currently an `application/json` record with a non-Problem-Details shape.
- Numou Security already has a more complete RFC 7807-style path (`Problem`, `ProblemMapper`, `ProblemResponses`, `ApiExceptionMapper`) with a correlation ID and a generic fallback for unknown failures. It is a candidate implementation to reconcile with Foundation, not a reason to make Security the ecosystem owner.
- Identity has separate exception mappers and response records. Its mapper recognizes only a small hard-coded set of codes, defaults unknown codes to 400, and its authorization mapper classifies based on message text and returns the exception message.
- Finance and Commerce contain capability-local error constants and exceptions. The inspected examples include subscription/offering error constants, accounting rule violations, Syirkah REST mapping and a currency BusinessException mapper. Their public mapping and message-safety policies are inconsistent.
- Reliability already owns a separate retry classification and backoff policy. Error identity and retry execution policy must be related by contract, but must not be collapsed into a single retryable boolean on an error descriptor.

This pass is representative, not exhaustive. It does not establish every consumer, all REST/event/workflow paths, all capability catalogs, Maven dependency convergence, CI compatibility, or Andalus licensing status. Do not start M1 implementation until the remaining audit rows in the source-audit document are closed.


## 3.5 Second representative audit pass — split capability boundaries

The second pass inspected additional Security, Identity, Finance, Commerce, Notification, Survey and Feedback source paths. The detailed evidence is in [UNIFIED-ERROR-CONTRACT-M0-SOURCE-AUDIT.md](UNIFIED-ERROR-CONTRACT-M0-SOURCE-AUDIT.md).

Important design refinement: a shared error identity must be separate from public disclosure policy. Survey and Feedback consume the same Survey domain error enum but intentionally expose different HTTP statuses and response details. Public invitation and anti-enumeration boundaries may need to collapse distinctions or suppress detail while preserving internal identity and correlation. Do not force one public response shape onto every endpoint.

Other findings include Security classifying NullPointerException as a client 400, Currency exposing raw validation property paths/messages, and separate Commerce/Notification backoff implementations with different jitter semantics. These require targeted fixes or further operational analysis; they do not justify blanket mapper replacement or retry-policy consolidation.


## 3.6 Third audit pass — Maven and Andalus compatibility gates

Static POM inspection confirms that Foundation Application is structurally the best existing location for the framework-neutral Numou contract: it depends on the Foundation domain artifact and Mutiny, without direct Quarkus or JAX-RS dependencies. Foundation Adapter is the natural optional REST integration layer. This remains provisional until effective-POM and dependency-tree verification is completed.

A significant Andalus integration blocker is now confirmed: the repository root `LICENSE.md` states Apache-2.0, but the inspected `andalus-error-spi` source files carry explicit PolyForm Noncommercial headers. The error module also targets Java 25, while Numou's shared parent targets Java 21. Do not consume or copy this artifact until the file-level licensing conflict and Java compatibility are resolved. The audit report records the exact evidence.

The split repositories also show Quarkus patch-version drift (for example Survey 4.0.1 versus the shared Numou parent/Feedback 4.0.2). This is an integration verification concern, not a reason to couple the error contract to Quarkus.


## 3.7 Finance boundary finding — payment error disclosure

A deeper Payment REST source inspection found broad exception catches in payment creation and webhook handling that return the raw exception message in public 500 responses; validation exceptions are also returned verbatim. Treat this as a P0 security/privacy remediation candidate. Confirm the supported runtime boundary and provider exception contents before patching. The remediation must preserve payment idempotency and must not alter retry, capture, refund, settlement or reconciliation behavior.
