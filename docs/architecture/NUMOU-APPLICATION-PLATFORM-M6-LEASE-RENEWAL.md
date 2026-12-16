# M6 — Installation Outbox Lease Renewal

## Problem

M5 fences worker-driven installation transitions and delivery acknowledgements by tenant, event, worker, token, and unexpired lease. A fixed lease can nevertheless expire while a valid host provisioning operation is still running. A second worker may then reclaim the event while the first host operation remains in flight.

## Contract

- A worker may renew only the exact currently leased row identified by tenant, event ID, worker ID, and lease token.
- Renewal is allowed only while the existing lease is still unexpired. An expired lease cannot be resurrected.
- Renewal extends the deadline from the supplied current time and does not change the owner or fencing token.
- Lease duration remains bounded to ten minutes, matching the claim contract.
- A failed or rejected heartbeat terminates the dispatcher's wait with an explicit lease-lost/storage failure. The dispatcher does not proceed to installation completion or acknowledgement under that lease.
- The heartbeat runs only while the external provisioning stage is outstanding and is cancelled when that stage completes.

## Persistence

The PostgreSQL adapter performs one tenant-scoped conditional update. A zero-row update means the worker no longer owns an active lease. The operation increments the outbox version and is protected by the existing tenant RLS policy. No schema or event payload change is required.

## Delivery and side-effect guarantees

The outbox remains at-least-once. The stable provisioning operation ID must be honored by host adapters. A heartbeat cannot forcibly stop an external operation already in progress when ownership is lost; adapters must make repeated calls with the same operation ID safe. A new worker can reclaim the event after expiry and resume from durable installation state.

## Verification scope

- PostgreSQL integration coverage verifies renewal succeeds for the current lease and rejects a different owner, token, or expired lease.
- Dispatcher heartbeat tests should cover renewal during a pending operation and lease-loss handling.
- The Maven/Testcontainers and GitHub Actions results are reported separately from source changes; no test is considered passed until CI reports success.
