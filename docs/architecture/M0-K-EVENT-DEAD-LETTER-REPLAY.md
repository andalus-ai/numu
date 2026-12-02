# M0-K — Event dead-letter replay lifecycle

## Ownership and selected contract

The Event application owns replay orchestration and its authorization, serialization, and publisher ports. The PostgreSQL adapter implements the public `DeadLetterReplayStorePort`; replay persistence is not owned by a second application-specific operations interface.

## Changes

- Remove the obsolete `DeadLetterReplayOperations` / `PostgresDeadLetterReplayOperations` pair. That path referenced model types that were not present and used a second schema/state machine (`event_dead_letter_record`, `CLAIMED`, `PUBLISHED`) beside the active SPI implementation.
- Keep the original V1 migration immutable for installations that may already have applied it. Its source-key capture schema is now explicitly documented as legacy; the active replay claim/audit lifecycle is the V103 SPI schema.
- Add V104 to enforce a composite (`dead_letter_record_id`, `tenant_id`) reference from audit rows to replay records. The tenant is now checked by PostgreSQL as well as the adapter.
- Validate bounded, non-blank failure codes before writing terminal failure state.
- Extend PostgreSQL integration tests to cover failed-attempt retry, monotonically increasing attempt counts, append-only audit outcomes, invalid failure-code rejection, and cross-tenant audit-reference rejection.
- Add a dedicated PostgreSQL 16 service workflow so the adapter integration tests run with an actual database instead of silently skipping when `NUMOU_TEST_POSTGRES_URL` is absent.

## Lifecycle guarantees

1. Authorization is checked before replay state is acquired.
2. The serialized event is deserialized and checked against the declared event type and tenant before claim acquisition.
3. A single transaction locks the replay record, validates tenant/type/payload hash identity, increments the attempt, assigns a lease token, and appends the CLAIMED audit row.
4. A live lease returns IN_PROGRESS; a completed record returns ALREADY_COMPLETED; expired/failed records may be reclaimed.
5. Completion/failure is fenced by tenant, record ID, claim token, state and unexpired lease. The state transition and terminal audit append are atomic.
6. Replay audit rows are append-only and cannot be associated with a different tenant's replay record.

## Explicit limitation

The Kafka connector currently routes exhausted records to a configured DLQ topic and preserves source topic/partition/offset and event-type headers. This milestone does not claim a production DLQ-topic ingestion/inspection API: the trusted caller of `ReplayDeadLetterCommand` still supplies the source payload and stable dead-letter record ID. A later adapter milestone should add a secured reader/capture contract and bind that identity to Kafka's source coordinates without exposing broker internals to the Event application.

## Verification

The dedicated workflow compiles and tests Event application plus the PostgreSQL adapter with PostgreSQL 16. The database tests are configured to run rather than assume-skip. Results are reported by GitHub Actions; this document does not pre-claim a passing run.
