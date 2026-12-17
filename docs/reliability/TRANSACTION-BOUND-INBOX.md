# Transaction-bound inbox completion

## Problem

The reactive `InboxStorePort` records arrivals, acquires processing leases, and
marks events handled through a reactive PostgreSQL pool. A JDBC consumer cannot
use that pool operation to complete its inbox receipt in the same transaction
as its domain write. A crash after the domain commit but before reactive
`markHandled` therefore requires a separate domain-side receipt to make replay
safe.

## Contract

`JdbcInboxCompletionPort` adds a narrow caller-owned-connection operation.
The consumer performs its domain mutation and `markHandled(connection, ...)`
on the same JDBC connection with auto-commit disabled, then commits once.

The adapter:

- never opens, closes, commits, or rolls back the caller's connection;
- rejects closed connections and auto-commit mode;
- completes only when the event key, current claim token, and unhandled state
  match;
- uses the claim token as a fencing token;
- does not treat lease expiry by itself as token revocation. A token is fenced
  when a competing claimant replaces it. This avoids rejecting a still-current
  worker merely because its domain transaction ran longer than the lease;
- returns `false` for a missing, handled, or superseded event so the caller
  must roll back its domain transaction rather than assume completion.

## Processing sequence

1. Record arrival and acquire a lease through the existing `InboxStorePort`.
2. Begin a JDBC transaction on the consumer's connection.
3. Revalidate authoritative event and tenant context.
4. Apply the domain mutation.
5. Call `JdbcInboxCompletionPort.markHandled` with the same connection and
   claim token. If it returns false, roll back.
6. Commit the transaction. The domain mutation and handled state become
   visible together.

The arrival/lease phase is not part of this transaction. The guarantee is
atomicity of the domain mutation and inbox completion, not exactly-once
delivery. Delivery remains at-least-once; consumers must remain idempotent.

## Tenant and security requirements

The existing inbox schema has no separate `tenant_id` column. Consumers must
therefore use a tenant-qualified event key (for example,
`<tenant UUID>:<producer event ID>`) consistently for arrival, claim,
completion, and lookup. Never trust a tenant value embedded only in an event
payload; resolve it from authenticated transport/runtime context and compare
it with the envelope.

The shared inbox's existing schema and reactive API remain compatible. This
change does not add domain-specific tables, alter event payloads, or require
reactive consumers to adopt JDBC.

## Non-goals

- No automatic transaction management or connection acquisition.
- No conversion of the existing reactive inbox implementation.
- No guarantee that external side effects (HTTP calls, hardware commands,
  broker publication) participate in a database transaction.
- No exactly-once delivery claim.
