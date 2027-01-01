# Consumer-scoped inbox and aggregate revision guard

## Ownership

Numou Reliability provides reusable delivery mechanics. Each business capability still owns its event handler, domain mutation, authorization, and decision about whether a producer's aggregate revision sequence must be contiguous.

## Consumer identity and deduplication

A receipt is uniquely identified by `(consumer_name, event_id)`. The consumer name is a stable logical subscription identity, not a deployment or pod name. Two independent consumers can process the same event once each; redelivery to one consumer is suppressed. Existing callers use the compatibility consumer name `default`.

The shared inbox does not infer tenant identity from an untrusted payload. Until the inbox schema is migrated to a first-class tenant column, consumers must use a tenant-qualified event key consistently (for example `<trusted tenant UUID>:<producer event ID>`). The aggregate cursor separately stores tenant UUID as a first-class key.

## Transaction boundary

For JDBC consumers, record arrival and acquire a lease through `InboxStorePort`. In the consumer's own JDBC transaction:

1. Revalidate the authenticated tenant and event envelope.
2. Apply the consumer's domain mutation.
3. Advance the aggregate cursor with `JdbcAggregateRevisionPort`, using the exact previously observed revision.
4. Complete the inbox receipt with `JdbcInboxCompletionPort` using the same connection and claim token.
5. Commit once. If either compare-and-set returns false, roll back the whole transaction.

The domain effect, cursor advance and inbox completion must commit or roll back together. The adapter never acquires, commits, rolls back or closes the caller's connection. Do not perform remote side effects inside this transaction; write a local outbox event instead.

## Revision semantics

The cursor is a compare-and-set monotonic guard scoped by tenant, logical consumer, aggregate type and aggregate ID. A consumer supplies its expected current revision and the incoming revision. Concurrent or stale handlers cannot both advance from the same expected revision.

The shared guard intentionally does not require `incoming = current + 1`: aggregate revisions may advance for internal changes that do not emit integration events, and multiple event contracts may have different sequence semantics. If a producer contract guarantees a contiguous event sequence, the owning consumer must validate that sequence before applying effects and retry/defer gaps rather than skip them. Do not use timestamps or event IDs as substitutes for an aggregate sequence.

## Delivery guarantees and retention

Delivery remains at-least-once. This provides effectively-once local database effects only when all local writes, cursor advancement and inbox completion share one transaction. External effects require an outbox and their own idempotency. Keep inbox receipts for at least the maximum replay horizon; retention must be an explicit tenant/data-governance policy.
