# Quarkus 4.0.1 Upgrade — M0

- **Status:** Upgrade implementation in progress; verification gates are automated in CI
- **Target:** Quarkus 4.0.1
- **Runtime baseline:** Java 21 (already established by Core)
- **Scope:** Core Maven platform and Quarkus-backed adapters

## Version alignment

The Quarkus platform BOM is aligned to `4.0.1` in both:

- `core/parent/pom.xml`: shared parent consumed by independently built Numou repositories.
- `core/pom.xml`: Core reactor's explicit dependency-management override.

No Java baseline change is required: Core and the shared parent already compile with Java 21. Java 25 is optional, not a prerequisite.

Mutiny is now version-managed by the Quarkus 4 BOM in both reactors. Do not pin a separate Mutiny version in the shared parent or Core: the Quarkus 4 Vert.x integration calls `Infrastructure.setDefaultExecutor(Executor, boolean)`, which is not present in the old explicit Mutiny 2.6.2 override. The override caused a runtime `NoSuchMethodError` when Quarkus tests booted even though compilation succeeded.

## Jackson 3 migration

Quarkus 4 uses Jackson 3. The migration changes databind/core packages and Maven coordinates from `com.fasterxml.jackson.*` to `tools.jackson.*`; `com.fasterxml.jackson.annotation` remains unchanged.

The shared money-safe mapper policy is now builder-based because Jackson 3 mappers are immutable:

- preserve BigDecimal scale in JSON tree nodes;
- write BigDecimal values in plain notation;
- ignore unknown properties for rolling snapshot compatibility.

The Quarkus customizer now implements `JsonMapperBuilderCustomizer` and configures the Jackson 3 `JsonMapper.Builder`. Explicit Jackson databind dependencies use `tools.jackson.core:jackson-databind`. The Plugin Engine's manifest validator now uses NetworkNT JSON Schema Validator `3.0.9` (the Jackson 3 line), `SchemaRegistry`, Jackson 3 nodes and the new `Error` API. Event serializers, the JSONB document repository and their tests have also moved to Jackson 3. The unused Jackson 2 dependency was removed from the Foundation adapter.

The tests cover decimal scale, plain-number output and tolerant snapshot reads.

## Major-version compatibility review

Quarkus 4 includes breaking upgrades to Vert.x 5, Netty 4.2, Jackson 3, Hibernate ORM 8 / Jakarta Persistence 4, Hibernate Reactive 5.1, CDI 5 and Jakarta REST 4. Core already targets Java 21.

Review areas before considering the migration complete:

1. Search every Core source set and dependency tree for remaining Jackson 2 databind/core packages and artifacts. Keep Jackson annotations on the `com.fasterxml.jackson.annotation` namespace; Quarkus 4 and NetworkNT 3 still use that annotation package.
2. Compile all Quarkus-backed adapters and run their tests, including JSON snapshot/event compatibility tests.
3. Review direct Vert.x and reactive SQL client usage for callback API removals and Vert.x 5 changes.
4. Review Hibernate ORM/Reactive query behavior, flush ordering, dialect/database-version assumptions and schema validation.
5. Review gRPC integrations and OpenTelemetry defaults if/where those extensions are used.
6. Verify downstream capability repositories that inherit `numou-parent` against the new Quarkus BOM before publishing the updated parent.

## Verification

The dedicated Quarkus upgrade workflow checks:

- Quarkus BOM alignment and Java 21 baseline;
- the migrated Jackson customizer and money serialization regression tests;
- compilation and tests for the Quarkus runtime, Event Kafka/PostgreSQL adapters, Observability adapter, and Planning PostgreSQL adapter dependency closures.

The first run showed that `reliability-adapter` cannot resolve `numou-security-spi:0.1.0-SNAPSHOT` because the Security capability source is no longer in this repository and the artifact is not available from the configured package repositories. `aggregate-persistence` depends on that adapter, so both are temporarily excluded from this Quarkus verification command. This is a cross-repository contract/publication prerequisite, not a Quarkus 4 source incompatibility. Do not restore Security source into Core to make the workflow green.

This workflow does not by itself certify every extracted capability repository or a production deployment. The downstream repository matrix and integration/native-image checks remain release gates.

## Rollback

Revert the Quarkus platform version in both POMs together with the Jackson 3 API migration commits as one coordinated rollback. Do not downgrade only the BOM while leaving Jackson 3 source imports and immutable builder customizers in place.
