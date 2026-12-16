# M8 — Tenant-Scoped Operator Inspection Pagination

## Problem

The installation operator read APIs returned at most 100 records. Operators could not traverse older transition history, dead-letter records, or redrive audit entries without increasing an unbounded limit or adding offset pagination. Offset pagination is unstable under concurrent inserts and becomes increasingly expensive for long histories.

## Contract

M8 adds bounded keyset-page operations for:

- installation transition history, ordered by `revision DESC, event_id DESC`;
- dead-letter inspection, ordered by `occurred_at DESC, event_id DESC`;
- redrive audit history, ordered by `occurred_at DESC, audit_id DESC`.

Each request accepts a page size from 1 through 100 and an optional typed cursor. The adapter fetches at most page-size plus one row to determine whether another page exists. A next cursor is emitted only when another page is available.

Transition history uses its monotonic revision as the keyset boundary. Dead-letter and redrive history use the timestamp plus unique UUID tuple so records sharing a timestamp are not skipped or repeated.

## Security and compatibility

- Every query remains tenant-filtered and executes inside the existing transaction-local tenant RLS context.
- The application service performs the same host-provided inspect authorization before every page read.
- Cursor type is checked per query family; a transition cursor cannot be used for dead-letter or redrive history.
- Cursors are query/tenant scoped. HTTP or remote hosts should serialize them as opaque, integrity-protected tokens and bind them to the authenticated tenant and query parameters. The typed cursor is an application contract, not a bearer credential.
- Existing list methods remain available and return the first page, preserving their signatures and bounded behavior.
- No schema migration, event change, or lifecycle transition change is required.

## Verification

PostgreSQL integration coverage verifies transition history traversal across multiple pages with no duplicate or skipped revisions. CI results are reported separately from source changes; PostgreSQL/Testcontainers execution must complete in the repository workflow before this milestone is considered verified.
