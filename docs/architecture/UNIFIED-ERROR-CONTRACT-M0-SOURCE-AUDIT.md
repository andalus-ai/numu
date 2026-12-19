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
