# M9 — Worker Scheduler Sharing and Lease Heartbeat Capacity

## Problem

The tenant installation worker created one private polling thread per tenant. At larger tenant counts this makes thread usage grow with tenant count even though each poll is asynchronous and short-lived.

Provisioning lease renewal also used one process-wide scheduled thread. A slow renewal callback could delay heartbeats for unrelated provisioning operations, increasing the risk of lease expiry and duplicate external attempts.

## Changes

- `ApplicationInstallationOutboxManagedWorker` accepts an optional host-owned `ScheduledExecutorService`.
- Hosts can schedule many tenant workers on a bounded shared scheduler rather than allocating one thread per tenant.
- A worker cancels only its own scheduled polling task on stop. It never shuts down a host-owned scheduler.
- Existing constructor behavior remains compatible and continues to create a private scheduler.
- `ApplicationInstallationOutboxDispatcher` accepts an optional host-owned heartbeat scheduler.
- The default heartbeat scheduler is a bounded shared pool (2–8 threads, based on available processors), rather than a single thread.
- Existing dispatcher constructor behavior remains compatible.
- Tests cover independent worker stop behavior on a shared scheduler and continued lease renewal while provisioning remains pending with a host-owned heartbeat scheduler.

## Lifecycle and sizing guidance

- The host owns shared scheduler lifecycle and must keep schedulers active until all dependent workers/dispatchers have drained.
- Use a bounded scheduler with enough capacity for expected simultaneous tenant polls and in-flight provisioning heartbeats.
- Do not run blocking provisioning or database operations on scheduler threads; the worker/dispatcher contracts remain asynchronous.
- Database lease ownership and fencing remain authoritative across replicas. Sharing a local scheduler does not replace distributed coordination.
- Existing one-worker-per-tenant identity and no-overlapping-poll guard remain intact.

## Compatibility and scope

- No schema, event, domain transition, or outbox lease contract changes.
- Existing constructors remain source-compatible.
- No package publication or host wiring changes are included. Hosts opt into shared schedulers through the new overloads.
- This milestone improves scheduler resource scaling; it does not claim a universal tenant capacity. Production sizing still depends on database pool limits, event volume, provisioning latency, and scheduler sizing.

## Verification

The PR adds unit coverage for shared scheduler ownership and heartbeat scheduling. Run the Application Platform Maven/Testcontainers verification and the repository architecture/Maven workflows before treating this milestone as verified.
