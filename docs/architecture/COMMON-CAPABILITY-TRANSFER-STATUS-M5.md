# Common Capability Transfer Status — M5

- **Snapshot:** 2026-12-17
- **Repository:** `andalus-ai/numu`
- **Branch:** `chore/common-capability-reconciliation-m5`
- **Decision:** preserve both Common source trees; neither destination has accepted implementation.
- **Scope:** `common/quantity` and `common/numou-communication`, including destination repository state and visible in-repository consumers.

## Executive result

The destination repositories `andalus-ai/numou-quantity` and `andalus-ai/numou-communication` both exist on GitHub but are empty repositories at this snapshot: GitHub reports `size: 0`, and recursive tree requests return HTTP 409 (empty Git repository). They have no source tree, Maven reactor, POM, tests, workflow, release or publication evidence. Repository creation is not a source transfer.

**No source files are deleted or relocated in M5.** The existing implementations remain the only visible source of truth in `numu`. Do not mark either capability Staged, Migrated or Verified based solely on the destination repository name.

## Quantity

### Source evidence

The live recursive tree contains 27 entries under `common/quantity/`: 10 files, including three POMs, four production Java classes and two JUnit tests.

- Reactor: `common/quantity/pom.xml` (`numou-quantity`, packaging `pom`).
- Modules: `bom` and `quantity-domain`.
- Domain artifact: `tech.kayys.numou:numou-quantity-domain`.
- BOM: `tech.kayys.numou:numou-quantity-bom`, manages the quantity-domain artifact.
- Domain source: `Quantity`, `QuantitySchedule`, `QuantityScheduleLine`, and `UnitOfMeasure`.
- Tests: `QuantityTest` and `QuantityScheduleTest`.
- The quantity reactor inherits `numou-parent` from `../../core/parent/pom.xml`; the domain POM declares JUnit Jupiter and ArchUnit test dependencies.

### Destination evidence

`andalus-ai/numou-quantity` has no commits or files. There is no destination AGENTS.md, POM, Java source, test suite, workflow, release or published-artifact evidence.

### Decision

Keep `common/quantity` intact and independently buildable. It is not a child of `common/pom.xml`; do not add it to the Common reactor as a shortcut. The destination repository is an empty reservation, not an accepted extraction.

### Transfer acceptance gates

1. Populate the destination with source and tests while preserving history or documenting the source commit and complete file manifest.
2. Establish its own parent/reactor and capability-scoped BOM with valid relative paths and unique GAVs.
3. Add CI for Maven model validation, unit tests and architecture checks; prove a clean checkout build without locally installed snapshots.
4. Inventory all consumers of `numou-quantity-domain` and `numou-quantity-bom`; migrate coordinates and verify dependency direction.
5. Publish a versioned artifact and verify a real consumer against it.
6. Only then remove the source copy from `numu` in a separate reviewed cleanup step.

## Communication

### Source evidence

The live recursive tree contains 22 entries under `common/numou-communication/`: 11 files, including one POM and ten production Java classes. No test source files are present in this module's visible tree.

- Artifact: `tech.kayys.numou:numou-communication-domain`.
- The module inherits `numou-common` from `common/pom.xml`.
- The POM declares a dependency on `tech.kayys.numou:numou-foundation` at `${project.version}`.
- Domain source includes identifiers (`MessageId`, `NotificationId`, `TemplateId`), models (`Message`, `Notification`, `Template`) and value objects (`ChannelType`, `MessageStatus`, `MessageType`, `NotificationPriority`).
- `common/pom.xml` currently aggregates `bom`, `analytics` and `numou-communication`.
- `common/bom/pom.xml` manages `numou-communication-domain` as well as Analytics.

### Destination evidence

`andalus-ai/numou-communication` has no commits or files. There is no destination AGENTS.md, POM, Java source, test suite, workflow, release or published-artifact evidence.

### Decision

Keep `common/numou-communication` intact. It is a real child of the Common reactor, so removing it later requires coordinated updates to `common/pom.xml`, `common/bom`, any relevant build workflows, documentation and consumers. Do not remove its BOM entry or reactor membership until an authoritative replacement artifact and consumer migration are verified.

### Transfer acceptance gates

1. Populate the destination with all ten production classes and add tests for message/notification/template invariants and value-object behavior.
2. Decide whether Communication is a standalone capability with its own parent/reactor/BOM or a module in a broader Messaging capability; record the ownership decision and GAVs.
3. Replace accidental dependency on the Common aggregator with the correct published Foundation contract; verify dependency direction and avoid importing Core implementation details into domain code.
4. Add independent CI and prove clean Maven build, tests and architecture checks.
5. Search and migrate all consumers of `numou-communication-domain` and the Common BOM entry.
6. Publish and verify a real downstream consumer before deleting the Common copy.

## Consumer search and limitations

GitHub code search in the accessible `andalus-ai` organization returned no matches for the exact artifact strings `numou-quantity-domain` and `numou-communication-domain`, and no matches for `common/quantity`. This is not proof that no consumers exist: code search may be unavailable or incomplete for unindexed repositories, private repositories, generated files or external consumers. A repository-wide POM scan and downstream build evidence remain required.

## Shared M5 decisions

- Empty destination repositories are not migrations.
- Preserve source, tests, POMs and current build paths until destination acceptance is evidenced.
- Do not invent placeholder modules or workflows in the empty destinations as a substitute for a source-to-target transfer.
- Keep Quantity outside the Common reactor; keep Communication in it until a verified move.
- Keep the Common BOM while it still owns Analytics and Communication entries. Its eventual removal is a later cleanup decision, not part of this transfer.
- Update this report with exact source commit, destination commit, manifests, consumer inventory, CI run and published coordinates when each transfer is performed.
