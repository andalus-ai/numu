# Common Reactor Removal Readiness — M8

- **Repository:** `andalus-ai/numu`
- **Snapshot:** 2026-12-20
- **Decision:** Common reactor and BOM must remain.
- **Scope:** live recursive tree, Common aggregator/BOM and Communication POM/source, destination repository metadata, scoped consumer searches and prior M7 Analytics reconciliation.

## 1. Current Common reactor

The live `common/pom.xml` declares three modules:

1. `bom`
2. `analytics`
3. `numou-communication`

The Common BOM (`tech.kayys.numou:numou-common-bom:0.1.0-SNAPSHOT`) manages:
- `tech.kayys.numou:numou-analytics-domain`
- `tech.kayys.numou:numou-communication-domain`

The aggregator inherits from `numou-parent` in `core/parent`. The BOM inherits from the Common aggregator. Removing either file now would orphan current reactor ownership/version alignment. The current live tree also has other `common/` directories outside this aggregator (including agent-integration, quantity and scheduling); do not equate deleting the aggregator with deleting all of `common/`.

## 2. Communication source inventory

- Source: `common/numou-communication`.
- GAV: `tech.kayys.numou:numou-communication-domain:0.1.0-SNAPSHOT`.
- Parent: `numou-common`, relative path `../pom.xml`.
- Dependency: `numou-foundation` at `${project.version}`.
- Tree: 22 entries; ten production Java files; no visible test sources.
- Domain concepts: Message, Notification, Template; MessageId, NotificationId, TemplateId; ChannelType, MessageStatus, MessageType, NotificationPriority.
- No application/service, SPI, provider adapter, persistence/migration, API contract or Communication-specific CI workflow was found in the source tree.

The source demonstrates message/notification/template domain definitions, not a complete multi-channel delivery capability. Delivery-provider adapters, retries and idempotency, receipts/status transitions, template rendering/versioning, recipient consent/preferences, tenant-scoped authorization, audit and outbox behavior need explicit application and adapter contracts plus tests.

## 3. Destination status

The repository `andalus-ai/numou-communication` exists, but GitHub reports repository size 0. Its default branch has no source tree, POM, tests, CI workflow or release evidence. Its name alone is not an accepted transfer.

Scoped organization searches for `numou-communication-domain`, `tech.kayys.numou.communication` and domain model names returned no consumer files. Search indexing and accessible-repository coverage are incomplete; this is not proof of no consumers.

## 4. Analytics remains a blocker

M7 established that Analytics is a business capability but the current source is a small Dashboard/KPI/Report-definition domain. No accepted destination, test parity, independent build or consumer migration was found. Analytics remains a Common reactor child and BOM-managed artifact. See [M7 Analytics Ownership Reconciliation](ANALYTICS-OWNERSHIP-RECONCILIATION-M7.md).

## 5. Decision

**Do not remove Common.** Keep:
- `common/pom.xml`;
- `common/bom/pom.xml`;
- `common/analytics`;
- `common/numou-communication`;
- current Common BOM management entries.

No source files, POMs, module declarations or artifact coordinates are deleted or relocated in M8.

The previous roadmap label "M8 — Remove Common reactor" is replaced by "M8 — Common reactor removal readiness". Actual removal must be a later milestone after every aggregated capability is independently owned and consumers are migrated.

## 6. Required removal gates

1. Reconcile Analytics and Communication into authoritative capability repositories with complete source/test parity.
2. Establish capability-owned Maven parents/reactors/BOMs and correct dependency direction.
3. Add domain invariant, application, adapter, persistence/contract and tenant-isolation tests as appropriate.
4. Verify clean independent builds, dedicated CI, published artifacts and compatibility/versioning.
5. Inventory all internal and external consumers, migrate imports and verify downstream builds.
6. Search all repositories for Common parent/BOM imports and resolve any remaining use of `numou-common` / `numou-common-bom`.
7. Re-run full repository Maven reactor/path/BOM/dependency audits; distinguish aggregator-owned modules from source directories outside the reactor.
8. Remove only obsolete Common aggregator/BOM scaffolding in a separate PR after the gates are satisfied.

## 7. Verification limits

This was a GitHub tree/POM/source/repository-metadata/search audit. No Maven build, unit/integration tests, publication check or runtime delivery test was run. No CI pass is claimed. Organization code-search absence does not prove absence of consumers.

## 8. Result

M8 is a readiness and safety milestone, not a deletion milestone. Common remains necessary for the two currently aggregated capability modules and their version alignment. The next useful work is to establish a real Communication capability destination and build/test contract, while keeping Analytics separately gated.
