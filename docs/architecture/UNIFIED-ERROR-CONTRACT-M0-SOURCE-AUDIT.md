# Unified Error Contract — M0 Source Audit (Representative Pass 1)

**Status:** In progress; representative source inspection, not an exhaustive sign-off  
**Date:** 2026-12-19  
**Related architecture:** [UNIFIED-ERROR-CONTRACT.md](UNIFIED-ERROR-CONTRACT.md)  
**Audit principle:** Reuse and reconcile existing implementations before adding artifacts.

## 1. Executive result

The current evidence does **not** justify creating a new `numou-error-*` module, registry, or central enum.

Numou Core Foundation already has a framework-neutral application error value and exception, domain exception types, and a REST adapter. Numou Security has a more complete RFC 7807-style response pipeline with correlation and safe handling of unknown failures. Identity, Finance, and Commerce contain additional local catalogs, exceptions, and response mappers.

The main problem is therefore contract fragmentation and inconsistent mapping/safety, not absence of all error infrastructure.

**Provisional direction:** Treat Foundation as the likely owner of the shared, transport-neutral identity/contract; reconcile Security's safe HTTP implementation as a candidate adapter pattern; retain domain code ownership in each capability; retain retry execution policy in Reliability. This is a direction for the next audit, not an approved implementation decision.

## 2. Repositories and evidence inspected

The following default-branch recursive repository trees were inspected, then selected source files and Maven POMs were fetched:

| Repository | Tree/source coverage in this pass | Evidence found |
|---|---|---|
| `andalus-ai/numu` | Recursive tree; selected Foundation error classes, adapter classes, Reliability retry classes, Application/Adapter POMs | Existing shared error and retry foundations |
| `andalus-ai/numou-security` | Recursive tree; selected REST mapper, Problem model/mapper, adapter POM | Security-specific RFC 7807-style response pipeline |
| `andalus-ai/numou-identity` | Recursive tree; selected REST mappers and adapter POM | Separate identity mapper implementations |
| `andalus-ai/numou-finance` | Recursive tree; selected Accounting, Subscription, Syirkah and Currency sources | Capability-local constants, exceptions and REST mappings |
| `andalus-ai/numou-commerce` | Recursive tree; selected Offering error constants and tree inventory | Capability-local constants and idempotency/concurrency exception classes |
| `andalus-ai/andalus-framework` | Recursive tree/path inventory only in this pass | Multiple error/failure/retry-related areas; detailed compatibility/licensing review remains open |

The GitHub code-search query returned no usable matches for several targeted searches, so the audit used recursive Git trees and direct file retrieval instead. Search absence is not evidence that an implementation or consumer does not exist.

## 3. Source findings

### 3.1 Numou Core Foundation

Observed files:

- `core/foundation/numou-foundation-application/.../result/ApplicationError.java`
- `.../ApplicationErrors.java`
- `.../ApplicationErrorException.java`
- `core/foundation/numou-foundation-domain/.../exception/DomainException.java`
- `.../BusinessRuleViolation.java`
- `.../InvalidStateException.java`
- `core/foundation/numou-foundation-adapter/.../rest/ErrorResponse.java`
- `.../BaseApplicationErrorExceptionMapper.java`

Positive foundations:

- `ApplicationError` is a small immutable code/message record and deliberately has no transport dependency.
- `ApplicationErrorException` preserves the structured value for inbound translation.
- Domain exception types are in Foundation Domain, separate from REST.
- Foundation Application's POM documents a dependency on the foundation artifact and Mutiny, not direct Quarkus/Hibernate/Kafka dependencies.
- Foundation Adapter depends inward on Foundation Application and exposes the shared JAX-RS mapper/response area.

Gaps and risks:

1. `ApplicationError` has only `code` and `message`; it has no explicit capability owner, category, safe message key, structured violations, catalog version, or diagnostic/public distinction.
2. `ApplicationErrors.internal(Throwable)` places `throwable.getMessage()` into the application error message. This is unsafe as a default public error path.
3. `ApplicationErrors.notFound(...)` emits `NOT_FOUND`, while `BaseApplicationErrorExceptionMapper.resolveHttpStatus` only recognizes codes ending in `_NOT_FOUND`; this generic code falls through to 400. The mapper's suffix heuristics are not a governed catalog-to-transport mapping.
4. The Foundation `ErrorResponse` is described as RFC-7807 compliant, but it currently contains `code`, `message`, `status`, and `timestamp`, is returned as `application/json`, and does not implement the standard Problem Details `type/title/status/detail/instance` shape.
5. `DomainException` carries message/cause but no stable error identity. A generic exception hierarchy cannot by itself provide stable API codes.
6. The generic mapper does not include the correlation ID in its response shape. Correlation infrastructure exists separately and needs an explicit response contract.

### 3.2 Numou Reliability

Observed files:

- `core/reliability/reliability-api/.../failure/FailureClassification.java`
- `core/reliability/reliability-api/.../retry/RetryPolicy.java`

Positive foundations:

- Failure classification distinguishes retryable, idempotent-only retryable, permanent and business rejection.
- Retry policy has bounded attempts, exponential delay and caller-supplied jitter input.

Boundary to preserve:

- This is execution/reliability policy, not an error-code catalog.
- A failure's stable identity may inform retry classification, but the retry decision must still consider operation idempotency, commit uncertainty, attempt state and the owning operation's recovery semantics.
- Further inspection is required for retry consumers and the event/outbox/workflow retry paths.

### 3.3 Numou Security

Observed files:

- `security-adapter/.../ApiExceptionMapper.java`
- `security-adapter/.../ProblemResponses.java`
- `security-application/.../problem/Problem.java`
- `security-application/.../problem/ProblemMapper.java`
- `security-adapter/pom.xml`

Positive foundations:

- `Problem` carries status, stable-looking code, title, safe detail and extensions.
- The adapter emits `application/problem+json` and includes a correlation ID.
- Unknown exceptions map to a generic 500 response; the real exception is logged server-side.
- Domain exception messages are passed through a PII redactor and bounded before they are exposed.
- Security already depends on Foundation Adapter, so its implementation is a natural consumer of Foundation conventions.

Risks/open questions:

1. `ProblemMapper.defaults()` uses its own string code vocabulary (for example `forbidden`, `invalid-state`, `business-rule`) rather than the generic Foundation `ApplicationError` codes. Reconcile naming and ownership instead of maintaining two global vocabularies.
2. `ApiExceptionMapper` maps arbitrary `WebApplicationException` statuses to synthetic codes such as `http-404`; decide whether these are transport errors or stable application errors.
3. `ProblemResponses.of` adds extension values after standard body fields. Confirm and constrain extension keys so an extension cannot overwrite `status`, `code`, `title`, `detail`, or `correlationId`.
4. The default mapper's safe-message behavior is better than Foundation's current throwable factory, but message safety and PII redaction still need domain-specific review; redaction is not a substitute for deliberately authored public messages.
5. Inspect CDI wiring and all Security consumers before promoting this mapper as a shared adapter.

### 3.4 Numou Identity

Observed files:

- `numou-identity-adapter/.../ApplicationErrorExceptionMapper.java`
- `.../AuthorizationExceptionMapper.java`
- `numou-identity-adapter/pom.xml`

Findings:

- Identity already consumes Foundation's `ApplicationErrorException`, but maintains its own response mapper.
- It hard-codes `USER_NOT_FOUND` and `EMAIL_ALREADY_IN_USE`; all other codes default to 400. This mapping will silently misclassify future codes unless updated for each new code.
- `AuthorizationExceptionMapper` determines 401 vs 403 by inspecting a message prefix and returns the exception message to the caller. This is fragile and can disclose internal detail.
- Identity's adapter is configured for Quarkus 4.0.2 in the inspected POM. This is relevant for adapter compatibility testing, not a reason to make the error contract Quarkus-specific.

### 3.5 Numou Finance

Representative files inspected:

- `subscription/.../SubscriptionErrors.java`
- `accounting/.../RuleViolationException.java`
- `syirkah/.../SyirkahExceptionMapper.java`
- `common/numou-finance-currency/.../BusinessException.java`
- `.../BusinessExceptionMapper.java`

Findings:

- Subscription owns local constants including offering/subscription state, entitlement and quota errors. The Java package still uses `commerce.subscription`; ownership/package alignment should be checked separately after the repository move.
- Accounting's `RuleViolationException` has a `ruleCode`, but embeds that code and message in the exception message. A stable typed rule code exists in partial form; mapping, catalog ownership and public-safe message behavior need inspection.
- Syirkah maps several exception types to HTTP statuses, but uses message substring matching (`" already "`) to distinguish conflict from rule violation. It exposes exception messages for non-500 responses and creates a random reference instead of using the shared correlation context for unexpected failures.
- Currency's `BusinessExceptionMapper` returns the raw exception message in a generic `error` field and has no stable domain code.
- Finance contains multiple independently structured modules; this sample cannot be generalized to all Accounting, Payment, Wallet, Billing, Subscription, Tax, Treasury or Syirkah behavior.

Financial migration must be staged carefully. Do not change payment/settlement/accounting error mapping until the operation's idempotency and commit/reconciliation semantics have been audited.

### 3.6 Numou Commerce

Representative tree evidence includes:

- `offering/.../OfferingErrors.java`
- `marketplace/.../MarketplaceOrderConcurrentModificationException.java`
- `marketplace/.../MarketplaceOrderIdempotencyConflictException.java`
- Omnichannel retry policy classes.

The inspected `OfferingErrors` is a capability-local constant holder. Marketplace has explicit concurrency/idempotency exception types. These are useful domain signals, but the full source and all REST/event consumers were not fetched in this pass.

### 3.7 Andalus Framework

The recursive tree shows multiple distinct areas that must not be conflated without source-level review:

- `framework/andalus-common/.../error/{AndalusException,ErrorCode,ErrorResponse}`
- `framework/andalus-error-spi/.../error/{AndalusException,AndalusExceptionMapper,ErrorCode,ErrorCodeDoc,ErrorResponse,UnexpectedExceptionMapper}`
- `framework/andalus-execution-api/.../execution/failure/*`
- Execution/recovery and engine retry policies.
- Additional protocol-specific error models (A2A, A2UI, agent network, communication).

This confirms that Andalus has more than one error/failure-related surface. It does **not** yet establish which are public, published, active, duplicated, compatible, or suitable for Numou reuse. Detailed source, POM, license and artifact review remains a separate gate. Keep Andalus optional and do not introduce a dependency in this milestone.

## 4. Provisional source-to-target matrix

| Existing implementation | Provisional target responsibility | Action before migration |
|---|---|---|
| Foundation `ApplicationError` | Shared Numou transport-neutral error identity | Extend/revise only after contract design; preserve compatibility |
| Foundation `ApplicationErrors` | Shared platform error factories, if still needed | Remove unsafe throwable-message default; audit callers |
| Foundation Domain exception base types | Domain exception taxonomy | Add stable identity only where it adds value; avoid forced exception use |
| Foundation REST `ErrorResponse` / base mapper | Shared HTTP adapter implementation | Reconcile with Problem Details and Security's stronger mapper |
| Security `Problem` / `ProblemMapper` | Candidate shared REST presentation/mapping pattern | Extract only generic safe mechanics; keep security rules owned by Security |
| Identity mappers | Consumer-specific adapter mappings | Replace duplicate mapping after shared contract and compatibility tests |
| Finance/Commerce catalogs and exceptions | Capability-owned error catalogs | Preserve capability ownership; inventory all codes and consumers |
| Reliability classification/retry | Retry execution policy | Keep separate; connect via explicit classification/decision contract |
| Andalus error/failure packages | Optional neutral platform infrastructure | No reuse until API, dependency, license and commercial rights are verified |

## 5. Defects to prioritize in the next audit/implementation design

These are source-level observations, not yet patches:

1. **P0 — public error leakage:** Foundation throwable factory, Identity authorization mapper, Syirkah non-500 mapping and Currency mapper can expose exception messages.
2. **P0 — inconsistent HTTP classification:** Foundation suffix mapper and Identity default-to-400 switch do not provide complete governed mappings.
3. **P1 — incompatible response contracts:** Foundation's `ErrorResponse`, Security's Problem Details-like body, Identity's local records and Syirkah's Foundation response are inconsistent.
4. **P1 — unstable classification by message:** Identity and Syirkah contain message-string branching.
5. **P1 — correlation consistency:** Security carries correlation ID; other inspected mappers do not consistently use the same context.
6. **P1 — capability catalog governance:** Local string constants exist, but a global uniqueness/compatibility inventory has not been established.
7. **P2 — catalog metadata and localization:** Message keys, categories, capability identifiers, catalog versions and structured violations are not consistently represented in inspected classes.

## 6. Remaining M0 work — do not mark complete yet

- [ ] Inspect all Foundation modules, including event REST mappers, validation results, workflow failure models and all callers of `ApplicationErrors`.
- [ ] Enumerate all `ApplicationError` and `ApplicationErrorException` producers/consumers across every split repository.
- [ ] Inspect every Finance error mapper and public boundary, especially Accounting, Payment, Wallet, Billing, Subscription and Treasury; verify no payment or ledger side-effect retries are changed.
- [ ] Inspect all Security and Identity error producers, CDI wiring, REST resources and event contracts.
- [ ] Inspect Commerce, Customer/CRM, Logistics, Workforce, Support, Notification, Survey and remaining capability repositories.
- [ ] Inspect actual Maven parent POMs, BOM imports, published coordinates and dependency convergence. A POM snippet is not a dependency-tree audit.
- [ ] Inspect event/workflow/SDK failure envelopes and compatibility commitments.
- [ ] Inspect Andalus error SPI and common error source, their POMs, artifact publication and exact LICENSE files. Resolve commercial compatibility before reuse.
- [ ] Produce a complete error-code inventory and duplicate/semantic-collision report.
- [ ] Define migration tests and consumer compatibility windows.

## 7. Exit criteria

M0 is complete only when the remaining checklist is evidenced and the source-to-target matrix is updated with exact paths, owners, consumers, tests and risks. Until then:

- Do not create a new shared error module or registry.
- Do not rename published codes.
- Do not mass-replace capability exception types.
- Do not change payment/settlement retry behavior.
- Do not claim that all repositories conform to one response format.


### 3.8 Numou Core Event REST adapter and application middleware (additional inspection)

Additional Core source inspection covered:

- `core/event/event-adapter-rest-quarkus/.../OperatorInputExceptionMapper.java`
- `.../SecurityExceptionMapper.java`
- Foundation `ErrorHandlingCommandMiddleware` and `ErrorHandlingQueryMiddleware`

The Event REST adapter has separate local response records and maps invalid input and security exceptions to safe, generic messages. This is safer than echoing exception messages, but it creates another response schema/code vocabulary outside Foundation and Security. It does not use the shared Foundation `ErrorResponse` or Security's Problem Details model.

The Foundation command/query error middleware currently applies a configurable exception transformation function (identity by default). It does not itself classify failures into stable error descriptors or normalize transport responses. The class names therefore should not be interpreted as proof that a unified error contract is already implemented end-to-end.

These additional paths reinforce that Numou Core has multiple safe-but-incompatible and unsafe error boundary implementations. The next audit must trace their consumers and runtime registration before choosing a single adapter contract.


## 8. Second representative pass — split capability boundaries (2026-12-20)

This pass expanded recursive-tree inventory and source inspection across Security, Identity, Finance, Commerce, Logistics, Support, Notification, Survey and Feedback. It remains a representative source audit, not a complete producer/consumer or runtime-registration trace.

### 8.1 Repository inventory observations

- `numou-security`, `numou-identity`, `numou-finance`, `numou-commerce`, `numou-logistics`, `numou-support`, `numou-notification`, `numou-survey` and `numou-feedback` have readable Git trees on their `main` branch in this pass.
- `numou-customer` returned GitHub 409 (empty Git repository); it is not evidence of a migrated Customer/CRM implementation.
- `numou-workforce` tree retrieval failed with an unknown connector error; no completeness claim is made for Workforce.
- Logistics' current tree is small (107 entries) and its current visible source tree did not surface named error mappers or error catalogs. This is only a tree-path observation, not proof of no exception handling.

### 8.2 Security — more specific risks

The inspected `ProblemMapper.defaults()` is better than a raw generic mapper for unknown failures, but it registers `NullPointerException` as a 400 client error with “A required value is missing.” That risks misclassifying server defects as caller input errors. The mapper also passes messages from `DomainException`, `InvalidStateException` and `BusinessRuleViolation` through a PII redactor. Redaction/bounding does not prove a message is safe to publish; domain messages should be explicitly public-safe or translated through approved message keys.

The `ApiExceptionMapper` maps any `WebApplicationException` to a synthetic `http-{status}` code and a generic detail, preserving status. This is a reasonable transport fallback, but those synthetic codes should remain adapter-local rather than enter the global business catalog. Review whether copying arbitrary response status/headers from nested WebApplicationExceptions is intended and safe.

### 8.3 Finance — validation response leakage

The Currency `ValidationExceptionMapper` returns constraint property paths and validator messages directly. Constraint messages may be user-facing, but can also reveal internal field names or implementation detail; this needs a deliberately defined public validation-violation schema and allow-listed fields/messages. Its response is a different shape from the Currency `BusinessExceptionMapper`.

The Syirkah mapper has a status-classifier test, which is useful, but tests status only; it does not assert response schema, correlation propagation, sensitive-message behavior or mapper priority/registration. This is a test-coverage gap, not proof that the implementation is broken in every runtime.

### 8.4 Commerce and Notification — duplicated retry mechanisms

Commerce Omnichannel and Notification each own bounded exponential backoff implementations. Omnichannel's policy derives stable deterministic jitter from the tenant/provider/event identity and attempt count; Notification uses random jitter. These are different operational choices, not necessarily duplicates: event replay determinism may be useful in one path while randomized load spreading may be preferable in another. Before consolidating, inspect persistence/lease semantics, max-attempt ownership, idempotency keys and tests. Neither retry policy should be converted into an error catalog property.

### 8.5 Survey and Feedback — concrete cross-repository contract drift

Survey defines a domain-owned `ErrorCode` enum with `NOT_FOUND`, `INVALID_STATE`, `VALIDATION_FAILED`, `LIMIT_EXCEEDED`, `CONFLICT`, `FORBIDDEN` and `TIME_LIMIT_EXCEEDED`. Survey's REST mapper maps validation to HTTP 400 and returns `{code,message,details}`, including `exception.getMessage()` and details.

Feedback imports Survey's domain exception and enum but maps the same codes differently:

- `VALIDATION_FAILED` maps to 422 rather than Survey's 400.
- Feedback's public domain mapper emits only a lower-case `error` field and deliberately omits exception detail.
- Feedback's public input mapper emits only `error=invalid_request`.
- The runtime invitation mapper creates a third response shape (`{code,message}`) with explicit safe messages, `Cache-Control: no-store`, rate-limit `Retry-After`, and a generic logged 500 fallback.

This difference may be intentional because public invitation endpoints need stricter anti-enumeration behavior. The architecture must therefore distinguish a shared error identity from endpoint-specific disclosure policy and HTTP presentation. Do not force every endpoint to return the same detail fields or reveal resource existence. A shared contract should allow a public-safe projection/redaction policy per boundary while retaining stable machine identity where disclosure is appropriate.

The Survey enum currently uses generic names rather than globally namespaced capability codes. This may be acceptable as an internal enum, but a public cross-service contract needs a namespaced stable code and versioned compatibility rules.

### 8.6 Support and Notification — isolated local exceptions

Support's tree includes a ticket concurrency exception and a persistence outbox retry policy. Notification includes an unauthenticated REST mapper, a delivery retry policy and an idempotency conflict exception. These are signals of capability-local failure behavior, but their public mapping and complete producer/consumer paths have not yet been fetched in this pass.

### 8.7 Revised target principles from pass 2

1. Shared error identity must be separate from disclosure policy. Public invitation, authentication and other anti-enumeration endpoints may intentionally collapse or suppress distinctions.
2. A shared adapter should support safe endpoint-specific projections; do not standardize by forcing exception messages or details into every response.
3. Generic programming defects such as unexpected null dereferences must not be routinely translated into client 400 responses.
4. Validation violations need a stable, allow-listed schema; do not expose arbitrary property paths or validator messages by default.
5. Retry implementations require an operational audit before deduplication. Similar algorithms do not imply identical lease, attempt, replay or idempotency semantics.
6. Empty or inaccessible repositories are explicit audit blockers, not evidence of completed migration or absence of error handling.

## 9. Updated M0 exit status

M0 remains **in progress**. The second pass adds representative evidence but does not close the required exhaustive inventory. In particular, Maven dependency graphs, all error producers/consumers, workflow/event contracts, runtime mapper priority/registration, the full Finance payment/accounting surface, Customer/Workforce repository state, and Andalus licensing remain open.


## 10. Third pass — Maven ownership and Andalus reuse gate (2026-12-20)

This pass inspected representative parent/module POMs in Numou Core, Security, Identity, Finance, Survey and Feedback, plus Andalus build and error module metadata. This is static POM inspection only; no Maven effective-POM, dependency:tree, clean build, artifact download or package publication was executed.

### 10.1 Numou shared contract location is structurally viable

- Numou Core's `core/pom.xml` aggregates the technical platform modules and manages Foundation artifacts.
- `core/foundation/pom.xml` explicitly describes the Foundation dependency direction as Adapter → Application → Domain → Kernel.
- `numou-foundation-application` depends on `numou-foundation` and Mutiny, with no direct Quarkus/JAX-RS dependency in its inspected POM. This is the strongest current location for the framework-neutral contract, subject to module-level source and dependency checks.
- `numou-foundation-adapter` depends on Foundation Application and declares Jakarta REST/CDI APIs as provided. It also currently declares Quarkus Hibernate Reactive Panache and Arc as provided; determine whether these are actually required by the adapter sources before any dependency cleanup.

This supports the provisional ownership direction but does not prove every consumer can depend on the contract without cycles or version conflicts. The Maven reactor and dependency graph still need execution-based verification.

### 10.2 Extracted capabilities consume Foundation directly

- Security Application already depends on `numou-foundation-application`; Security Adapter depends on `numou-foundation-adapter` and Security Application.
- Identity Adapter consumes Identity Application and Security SPI, but the inspected adapter POM did not directly declare Foundation Adapter. It separately imports Quarkus 4.0.2 and owns its REST mappers.
- Finance Accounting Domain depends on `numou-foundation`; Accounting Application depends on `numou-foundation-application`; Accounting Adapter depends on `numou-foundation-adapter`.
- Split capability roots use the published Numou parent and Numou Core BOM/repository arrangement. The actual resolved artifact versions and transitive dependency graph were not obtained.

The next contract design should be placed at the lowest suitable existing Foundation layer and consumed through explicit dependencies; avoid making a new Quarkus adapter mandatory for pure domain/application modules.

### 10.3 Quarkus and Java version observations

The inspected Numou shared parent sets Java compiler release 21 and Quarkus platform 4.0.2. Core also manages Quarkus 4.0.2. Survey overrides Quarkus 4.0.1 in its root POM while Feedback uses 4.0.2. This version drift is relevant to adapter integration tests and must be normalized or explicitly justified, but it does not alter the framework-neutral contract design.

The Andalus error SPI inherits a parent build that sets `maven.compiler.release=25`; its own module POM also sets source/target 25. A direct artifact built with that target is not bytecode-compatible with Numou's Java 21 baseline. Even if the API is technically small and Jakarta REST is provided-scope, direct reuse is blocked unless Andalus publishes a Java-21-compatible artifact/variant or the platform baseline is deliberately raised.

### 10.4 Andalus licensing — material correction and unresolved file-level conflict

The repository root `LICENSE.md` states Apache License 2.0. However, the inspected `andalus-error-spi` source files `ErrorCode.java` and `ErrorResponse.java` each carry explicit PolyForm Noncommercial License 1.0.0 headers, including a commercial-use restriction. The module POM itself does not declare a license override or clarify the scope of those file headers.

Therefore, do **not** conclude that the error SPI is Apache-licensed merely because the repository root LICENSE.md is Apache 2.0. The source-level notices create a material license ambiguity/restriction that must be resolved by the rights holder or qualified legal review before copying, adapting, redistributing or depending on this code for commercial Numou use. A clean-room implementation against a separately approved contract may be an alternative, but it should not copy the restricted implementation.

The Andalus `andalus-common` tree also contains a separate legacy `ErrorCode` class with a different `WYN-CORE-...` code convention, while `andalus-error-spi` has a fixed enum and `CORE_001`-style identifiers. This is evidence of competing/legacy Andalus error vocabularies; their active consumers and source licensing must be separately audited.

### 10.5 Updated reuse decision

| Candidate | Current decision | Blocking evidence |
|---|---|---|
| Numou Foundation Application | Preferred owner for framework-neutral Numou contract | Complete dependency/consumer trace and API compatibility plan still required |
| Numou Foundation Adapter | Preferred home for optional REST/JAX-RS mapping integration | Reconcile existing Foundation and Security response implementations; verify adapter dependencies |
| Security Problem pipeline | Reuse design lessons; do not make Security the owner | Public-safe message policy and endpoint-specific disclosure rules need formalization |
| Andalus error SPI artifact | **Do not depend on or copy at present** | Per-file PolyForm Noncommercial headers conflict with repository Apache LICENSE.md; Java 25 target conflicts with Numou Java 21 baseline; active artifact/public API status not verified |
| Andalus common legacy ErrorCode | **Do not depend on or copy at present** | Different code vocabulary, unclear active status, dependency graph and source-level licensing not yet established |

### 10.6 Remaining M0 verification

- [ ] Resolve per-file Andalus licensing with rights holder/legal review; inspect all files that would be reused, not just the module POM or repository LICENSE.
- [ ] Confirm published Andalus artifact coordinates/version/repository and actual bytecode target, or explicitly rule out direct reuse.
- [ ] Run effective-POM and dependency:tree for Core Foundation, Security, Identity, Finance Accounting, Survey and Feedback in clean environments.
- [ ] Trace all consumers and CDI/JAX-RS mapper priority/registration in each deployable runtime.
- [ ] Complete Finance Payment/Wallet/Billing/Treasury error and retry audit.
- [ ] Complete all code catalogs, workflow/event failure contracts, and empty/inaccessible repository follow-up.

M0 remains open. No implementation module, runtime behavior, dependency or license change is authorized by this audit report.


## 11. Fourth pass — Finance public-boundary inspection (2026-12-20)

A deeper Finance pass inspected the Payment REST resource, Accounting Journal Entry REST resource, Accounting rule exception, Wallet domain/application exceptions, Currency mappers and Syirkah mapper.

### 11.1 Payment REST has a high-priority disclosure defect

The inspected `payment/numou-payment-rest/.../PaymentResource.java` catches broad `Exception` in payment creation and webhook handling, then includes `e.getMessage()` in the public 500 response. The payment-creation validation catch also returns the raw `IllegalArgumentException.getMessage()`. This can expose provider/internal failure details. The mapper is implemented inline in the resource as an `ErrorResponse(errorCode,message)`, not through a shared mapper. The webhook response path has another local vocabulary (`INVALID_SIGNATURE`, `WEBHOOK_ERROR`).

This is a P0 fix candidate, but do not patch it in the audit-only milestone: first establish which PaymentResource implementation is the supported production boundary, its current consumers, whether the gateway exception message can contain provider payload/credentials, and what stable error semantics exist in the payment service. A future fix should log the original cause with a correlation ID, return a safe generic public message for unexpected failures, and preserve deliberate 4xx business classifications.

### 11.2 Accounting REST relies on propagated command failures

The inspected Accounting `JournalEntryResource` dispatches CQRS commands and maps successful results to `Response`; it does not locally catch or translate failures. The Core Finance tree did not reveal an Accounting-specific `ExceptionMapper` by path name. This is not proof that there is no global mapper in the runtime composition; inspect the actual deployable Quarkus runtime and provider registration before concluding that exceptions leak or are handled generically.

Accounting `RuleViolationException` carries a typed `ruleCode`, but also concatenates the rule code and message into the exception message. It is an application-layer RuntimeException rather than a shared Foundation domain exception. Wallet `InsufficientFundsException` extends Foundation `BusinessRuleViolation`; `InvalidSignatureException` also extends BusinessRuleViolation despite documenting an HTTP 401 semantic. These examples show that HTTP status cannot be inferred from the Java exception superclass alone. The contract needs explicit stable error identity/classification and adapter-specific mapping.

### 11.3 Currency and Syirkah confirmation

Currency's `BusinessExceptionMapper` returns `e.getMessage()` directly as `error`; its validation mapper exposes property paths and validator messages. Syirkah's mapper uses a random UUID reference for unexpected errors instead of the existing shared `CorrelationContext`, and passes `t.getMessage()` through for all non-500 statuses. Its BusinessRuleViolation classification uses message substring matching to choose 409 vs 422. The existing unit test verifies only status classification.

### 11.4 Finance-specific priority and boundaries

- **P0:** Payment creation/webhook unexpected failure response includes raw exception messages; Currency business mapper and Syirkah non-500 responses can expose raw exception messages.
- **P1:** Payment has inline response contracts; Accounting command failures need runtime mapper/registration verification; Wallet signature failure's exception type does not express its documented 401 semantics without a code-aware adapter.
- **P1:** Accounting rule code is embedded in the exception message; promote it to structured stable identity only after catalog ownership and compatibility inventory.
- **P1:** Syirkah uses a generated reference instead of the shared correlation context; update only after verifying tenant/request context propagation and correlation filter setup.

Financial safety rule: no change to Payment, Wallet or Accounting retry/settlement/posting behavior is included or implied by this audit. Error response cleanup must not accidentally reclassify an operation as safe to retry or alter idempotency/commit semantics.


## 12. Fifth pass — deployable Finance runtime boundary trace (2026-12-20)

This pass moved from module-level mapper discovery to the deployable adapter composition. It inspected the current `numou-finance` repository source, including Payment REST/core, Accounting REST adapter/application CQRS, and the corresponding Maven POMs. This is source/POM inspection only; no Quarkus application was launched and no integration test or Maven dependency resolution was executed.

### 12.1 Payment REST is a separate, legacy Quarkus runtime boundary

Observed:
- `payment/numou-payment-rest` contains the deployable JAX-RS `PaymentResource` and a `@QuarkusTest` integration test class.
- Its POM directly depends on `numou-payment-core`, `numou-payment-method`, `numou-payment-gateway`, Quarkus REST/Jackson and Arc. It does **not** declare `numou-foundation-adapter` or a shared error adapter dependency.
- The `payment/pom.xml` imports Quarkus BOM **3.15.1** through a local `quarkus.version` property, while the finance root sets `quarkus.platform.version=4.0.2`. The child payment parent therefore has an explicit Quarkus 3.x override in the current source, not the Quarkus 4.0.2 platform claimed by the finance root. Resolve this version split as a separate runtime-baseline issue before assuming shared adapter compatibility.
- `PaymentResource.createPayment` catches `IllegalArgumentException` and returns its message as a 400 response; it catches broad `Exception` and returns its message as a 500 response. `handleWebhook` also catches broad `Exception` and returns its message as a 500 response. Logging currently records exception messages, not an explicit shared correlation identifier.
- The Payment REST test accepts 201, 400 or 500 for create-payment cases and does not assert that exception/provider details are absent from response bodies. The webhook test similarly allows multiple statuses without asserting safe error-body behavior.
- `PaymentService.createAndProcessPayment` persists a payment and then invokes the selected processor. Processor failures can therefore occur after a payment record is created; the public response must not imply that a failed request is safe to replay without checking persisted payment state and gateway side effects.

Implications:
- The raw-message disclosure finding is confirmed at the actual resource boundary, not merely inferred from an unreferenced mapper.
- The Payment REST module does not directly include Foundation Adapter in its declared dependencies. A Foundation mapper elsewhere in Numou cannot be assumed to handle this boundary.
- Do not blindly add a Foundation adapter dependency: first decide whether Payment should own a small REST projection or consume a neutral contract plus an explicitly selected adapter. Keep gateway/provider diagnostics internal.
- Add tests that force provider exceptions containing sentinel secrets and assert those values never appear in response bodies; separately verify typed validation errors, gateway declines, unknown outcomes, and correlation propagation.
- Preserve payment-state reconciliation/idempotency semantics. A network failure after gateway acceptance is an unknown outcome, not a retryable failure by default.

### 12.2 Accounting REST adapter includes Foundation Adapter, but mapper registration is not established

Observed:
- `accounting/numou-accounting-adapter` is explicitly described as a Quarkus microservice adapter and configures the Quarkus Maven plugin.
- Its POM directly depends on `numou-foundation-adapter`, Quarkus REST/Jackson, Arc, PostgreSQL, Flyway and Hibernate Validator.
- `JournalEntryResource` dispatches post, approve and reverse commands through `CommandBus`, returning a `Uni<Response>` from each dispatch. It has no local exception translation.
- The visible Foundation `BaseApplicationErrorExceptionMapper` is an abstract class implementing `ExceptionMapper<ApplicationErrorException>`; it is not itself a concrete provider registration. The source tree inspection did not establish a concrete `@Provider` subclass in the Accounting adapter. Dependency presence alone is not proof that this mapper is active for Accounting.
- `CommandBus` is an interface whose `dispatch` returns a Mutiny `Uni`. `DefaultCommandBus` returns a failed `Uni` when no handler is registered. The fetched source does not show an application-scoped annotation or CDI producer on that implementation; actual handler/producer registration must be verified in the deployable runtime.
- The Accounting adapter POM includes the Foundation Adapter, but the Accounting resource's failed Uni will still require a concrete, registered mapper or an explicit failure translation stage to produce the intended stable public contract.

Implications:
- Current evidence is insufficient to state whether Accounting failures become safe Problem Details, generic Quarkus 500 responses, or another shape. The exact runtime result remains an M0 blocker.
- Trace CDI producers, command handler registration, Quarkus bean discovery and all concrete `ExceptionMapper` providers in the assembled Accounting artifact before designing the shared adapter.
- Integration tests must exercise both a typed domain/application failure and an unexpected command-handler failure through HTTP, asserting status, media type, safe body, correlation ID and absence of stack/internal details.
- Do not catch and flatten all failed Unis in the resource; preserve typed failures and cancellation/reactive semantics.

### 12.3 Runtime composition matrix — current evidence

| Runtime | Foundation adapter declared? | Local resource translation | Concrete mapper registration verified? | Current conclusion |
|---|---:|---|---:|---|
| Payment REST | No | Inline `ErrorResponse`; raw exception messages | No shared mapper dependency/provider found in inspected composition | Confirmed public disclosure defect; separate Quarkus 3.15.1 override |
| Accounting adapter | Yes | No local catch in JournalEntryResource; failures propagate through Mutiny Uni | No | Runtime HTTP error shape remains unknown; CDI/provider trace required |

### 12.4 Updated M0 blockers

- [ ] Inspect Payment core/gateway processor exception types and determine which failures occur before/after external gateway acceptance; document outcome-unknown and reconciliation behavior.
- [ ] Verify Quarkus version resolution for Payment's nested parent against Finance's root 4.0.2 property using effective POM and reactor build.
- [ ] Trace Accounting's actual CDI command bus bean, handler registration, concrete JAX-RS providers and mapper priority in the assembled Quarkus runtime.
- [ ] Add or inspect HTTP integration coverage for safe error bodies and correlation propagation; current Payment tests do not assert disclosure safety.
- [ ] Inspect whether the Foundation mapper's generic suffix-based status resolution is overridden or extended by any concrete Accounting provider.
- [ ] Continue complete Finance error-code producer/consumer and operation-state inventory before authorizing M1 implementation.

M0 remains **in progress**. This pass confirms Payment's unsafe public error boundary and identifies a Quarkus version override; it does not prove Accounting mapper absence or its final HTTP behavior. No runtime source, payment retry, settlement, journal posting or dependency was changed in this audit pass.
## 13. Sixth pass — Finance producer, payment diagnostic propagation and Accounting failure semantics (2026-12-20)

This pass follows the source-level call paths one step beyond the REST resource. It uses the current `andalus-ai/numou-finance` default branch. No runtime source was modified and no tests/builds were run.

### 13.1 Accounting command bus wiring is present; failure identity is the gap

Confirmed in `accounting/numou-accounting-adapter/.../AccountingServiceProducer.java`:
- A CDI `@Produces @ApplicationScoped` method constructs `DefaultCommandBus`.
- It registers `PostJournalEntryCommand`, `ApproveJournalEntryCommand`, `ReverseJournalEntryCommand` and `CreateAccountCommand` handlers.
- The handlers are explicitly instantiated with application services/repositories; they do not need to be CDI-discovered individually for this registration path.
- The earlier concern that the command bus might simply have no runtime registration is therefore resolved for these four command types.

Remaining findings:
- `ApproveJournalEntryHandler` emits `IllegalArgumentException("Journal entry not found")` when the target is absent, and delegates state validation to `JournalEntry.approve(...)`. These are Java exception types/messages, not stable capability-owned error identities.
- `DefaultCommandBus` emits `IllegalArgumentException("No handler registered for command: " + command.getClass().getName())` when a command has no registered handler. If this reaches a REST boundary, it can be mistaken for client validation despite being a server wiring defect.
- The Accounting adapter's resource returns failed `Uni` values from the bus directly. No concrete Finance-wide or Accounting-specific JAX-RS `ExceptionMapper` appears in the inspected Finance source tree; the Foundation base mapper is abstract. This is strong source-tree evidence of no local concrete mapper in the inspected repository, not proof about externally supplied runtime extensions or Quarkus defaults.
- The `AccountingServiceProducer` does not register a `PostJournalEntryCommand`-adjacent command for every command class declared in the application API; this pass only confirmed the four explicit registrations and did not classify all other commands as reachable from this resource.

Decision:
- Keep the command bus wiring; do not replace it as part of error unification.
- Introduce typed error identity at the application/domain boundary, not by parsing exception messages in REST.
- Treat missing handler as internal configuration/programming failure (5xx), not a 4xx input error.
- Map typed not-found, state-transition, and business-rule failures explicitly while keeping unexpected exceptions generic and private.

### 13.2 Payment gateway diagnostics flow into persisted entity and public DTO

Confirmed source flow:
1. `MidtransGatewayProvider` and `XenditGatewayProvider` catch broad exceptions in create/status/cancel/refund paths and create `GatewayResponse` with `errorCode("INTERNAL_ERROR")` plus `errorMessage("... " + e.getMessage())`.
2. `AbstractPaymentMethodProcessor.convertToMethodResult` copies `GatewayResponse.errorMessage/errorCode` into `PaymentMethodResult`.
3. `PaymentService.updatePaymentFromResult` copies a failed result's `errorMessage` into `payment.notes`.
4. `PaymentResponse.fromEntity` maps `payment.notes` to the public DTO's `notes` field.
5. `PaymentResource.createPayment` returns that DTO on its success path; other API reads also return `PaymentResponse.fromEntity`.

This means the disclosure risk is not limited to the broad `catch (Exception)` response path. A gateway/provider exception may be persisted as payment notes and later returned through ordinary payment read endpoints. Provider HTTP error-body messages are also copied from gateway response bodies in some failure paths, so treating all gateway error text as safe is not justified.

Required remediation design (not implemented in this audit):
- Split public-safe failure identity/message from restricted provider diagnostics at the gateway boundary.
- Persist a safe status/code and a separately protected diagnostic reference or restricted diagnostic record; never persist raw provider exception text in a customer-visible notes field.
- Keep customer-authored payment notes distinct from machine-generated provider diagnostics.
- Redact secrets/PII in internal logs and avoid logging raw payloads or credentials.
- Add tests asserting provider sentinel text is absent from create responses and subsequent GET payment responses, while safe status/code remains available to authorized operators.
- Do not erase gateway decline semantics or turn an unknown outcome into a definite failure. A transport exception after a provider accepted a payment must remain reconcilable and must not automatically authorize replay.

### 13.3 Revised Finance runtime matrix

| Area | Confirmed source behavior | Error-contract consequence |
|---|---|---|
| Accounting command bus | CDI producer registers four handlers | Wiring exists; stable typed failure identity and HTTP mapping remain open |
| Accounting missing handler | Failed Uni with IllegalArgumentException containing Java class name | Classify as internal configuration failure, not user validation |
| Payment gateway adapters | Broad catches embed exception message in GatewayResponse | Provider diagnostics must remain internal |
| Payment application | Failed gateway message copied to Payment.notes | Diagnostic data enters persistent business entity |
| Payment API DTO | PaymentResponse exposes Payment.notes | Persisted provider detail can leak through ordinary read endpoints |

### 13.4 Updated M0 exit criteria

- [ ] Verify all Accounting command/query routes and handler registrations, including unregistered command types and CDI integration tests.
- [ ] Inspect all payment response DTOs and read endpoints for propagation of notes, provider messages, raw metadata, or other diagnostic fields.
- [ ] Inspect gateway HTTP clients and error-body parsing for credential/token/PII exposure; define a restricted diagnostic boundary.
- [ ] Verify payment transaction reconciliation and idempotency after provider timeouts/ambiguous failures before any remediation changes persistence or retry behavior.
- [ ] Design typed Accounting failure identities and concrete HTTP mapper registration with explicit 4xx/5xx semantics.
- [ ] Run effective-POM and dependency convergence checks for Payment's Quarkus 3.15.1 override after the runtime baseline is agreed.

M0 remains **in progress**. This pass resolves the Accounting command-bus registration uncertainty and confirms a persisted-to-public Payment diagnostic path. No production code, data model, payment retry, refund, settlement or journal-posting behavior was changed.
