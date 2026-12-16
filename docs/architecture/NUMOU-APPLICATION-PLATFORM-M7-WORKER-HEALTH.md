# M7 — Installation Worker Health and Operational Visibility

## Scope

Expose a bounded, read-only health snapshot from each tenant-scoped installation outbox worker. This fills the operational gap between durable outbox/dead-letter inspection and the runtime worker that polls and dispatches those events.

## Health contract

The worker snapshot reports:

- stable worker identifier and tenant scope;
- whether the scheduler is running and whether a dispatch pass is in flight;
- total dispatch passes started;
- consecutive dispatch failures;
- timestamps for the last pass start, last completion, and last successful completion;
- a stable, sanitized failure code.

The snapshot does not expose exception messages, stack traces, package data, installation payloads, lease tokens, or credentials. It exposes the current consecutive failure count, not an unbounded per-failure history.

## Lifecycle semantics

- A pass is counted only after the local in-flight guard is acquired.
- Synchronous dispatch exceptions and asynchronous failed completions use the same accounting path.
- Successful completion updates lastSucceededAt, clears the current failure code, and resets consecutive failures.
- Failed completion increments consecutive failures and sets WORKER_DISPATCH_FAILURE; raw exception details remain in logs owned by the host runtime.
- Graceful stop continues to drain an in-flight pass up to the configured timeout. A timeout remains an explicit stop failure; the health snapshot still indicates whether a pass is in flight.

## Architecture

The health view is a local application-worker snapshot, not a new persistence table or a second monitoring system. Hosts may adapt it to their existing metrics, health endpoints, or administrative surfaces. The Application Platform module does not depend on a specific metrics vendor or HTTP framework.

## Verification

Unit tests cover successful polling, failure visibility, recovery after a successful pass, and graceful stop. CI and Maven execution results are reported independently; source changes alone do not imply a passing build.
