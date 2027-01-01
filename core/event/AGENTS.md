# Core Event Agent Guide

Read [README.md](README.md) and the relevant Core architecture documents before
changing event contracts or adapters.

## Ownership and boundaries

- Core Event owns provider-neutral event envelopes, event delivery contracts,
  event-store contracts and reusable stream infrastructure.
- Business capabilities own their domain events and business invariants.
- Core Reliability owns transactional outbox/inbox, idempotency, retry and
  delivery reliability. Do not treat outbox records or broker offsets as
  canonical per-subscription stream sequence numbers.
- Keep domain/SPI code free of Quarkus, JDBC, Kafka and provider dependencies.
- Authentication and selector authorization remain at the trusted application
  or server boundary; storage ports are not authorization providers.

## Realtime stream rules

- Stream identity is tenant UUID plus a stable logical stream key.
- Sequence numbers are positive, contiguous and scoped to one tenant/stream.
- Validate that an appended envelope's tenant matches its stream tenant.
- Replay must capture one fixed high-water mark and use it for every page.
- Cursors must be opaque and bound to tenant, principal, stream and exact
  committed sequence. Principal identity comes from trusted authentication.
- Return explicit invalid-position/cursor and retention-gap outcomes. Never
  silently downgrade an unavailable replay to live-only delivery.
- A replay-complete barrier is emitted only after the captured high-water mark
  has been reached; concurrent live events must remain buffered until then.
- The in-memory implementation is volatile and process-local. Do not claim
  durable, multi-instance, transactional or production conformance.
- A durable adapter must coordinate sequence allocation, event append and the
  producing business transaction. Add real PostgreSQL concurrency and
  retention tests before enabling it.

## Verification

Run the focused event reactor first, then broader Core tests when practical.
Never claim tests or builds succeeded without actual tool evidence. Do not
merge PRs without explicit user authorization.
