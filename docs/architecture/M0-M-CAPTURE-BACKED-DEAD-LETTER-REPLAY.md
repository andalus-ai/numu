# M0-M — Replay from trusted dead-letter captures

## Scope

M0-M connects the immutable capture produced by M0-L to the existing fenced replay lifecycle. An operator supplies only the tenant, actor, capture ID, and recovery reason. The original event type and payload are loaded from the trusted capture store; callers cannot replace them in the replay request.

## Execution boundary

1. DeadLetterCaptureReplayService validates the operator context and replay reason.
2. DeadLetterReplayService.authorizeReplay delegates to its configured DeadLetterReplayAuthorizationPort and authorizes the actor for the tenant and exact capture ID before any capture-store lookup.
3. DeadLetterCaptureStorePort.find retrieves the immutable capture using both tenant ID and capture ID.
4. A missing capture returns an empty result and does not create a replay lease.
5. The application builds the existing ReplayDeadLetterCommand from the stored event type and original payload.
6. DeadLetterReplayService.replayAuthorized validates the deserialized envelope type and tenant before acquiring the existing fenced replay claim.
7. The existing replay store records claim/failure/completion audit and the publisher emits the validated envelope.

The package-scoped replayAuthorized method is intentionally not a public authorization bypass. The public replay(command) entry point continues to authorize before invoking the same execution path. The capture-backed service is in the same application package and invokes the package-scoped method only after the replay service's own configured authorization has succeeded for the exact record. This prevents the capture lookup and final replay from accidentally using different authorization implementations.

## Security and reliability properties

- Authorization occurs before capture lookup, so denied actors cannot use the service to probe record existence.
- Capture lookup is tenant-scoped. A record from another tenant is indistinguishable from a missing record at this boundary.
- Payload and event type are sourced exclusively from the immutable capture. The operator cannot substitute a different body under an existing capture ID.
- Envelope tenant and event type are validated before a replay claim or publish.
- Existing replay idempotency, lease fencing, retry, and append-only audit semantics remain authoritative and unchanged.
- A missing capture returns without creating a replay claim or publishing an event; a capture-store failure propagates before replay begins.

## Non-goals

This milestone does not add an HTTP operator endpoint, identity-provider integration, Kafka consumer subscription, or broker-to-database distributed transaction. Hosts must compose the application service behind their authenticated operator boundary and preserve M0-L's trusted source headers at capture time.

## Verification

DeadLetterCaptureReplayServiceTest covers authorization-before-lookup, immutable payload sourcing and digest, tenant scoping, missing captures, and rejection of cross-tenant deserialized envelopes. The existing replay service/store tests continue to cover lease fencing, idempotency, publication, and audit behavior.
