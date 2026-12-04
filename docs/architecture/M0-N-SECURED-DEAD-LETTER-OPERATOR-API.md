# M0-N — Secured dead-letter operator API

## Scope

M0-N adds an optional Quarkus REST transport for the Event application's existing trusted dead-letter inspection and capture-backed replay services. It does not move HTTP or security-framework dependencies into Event domain or application modules.

## Endpoints

- `GET /internal/operations/events/dead-letters/{recordId}` inspects the immutable capture and returns its source coordinates, tenant, event metadata, failure details, original payload, and capture timestamp.
- `POST /internal/operations/events/dead-letters/{recordId}/replay` accepts only a JSON recovery reason. The original event type and payload are loaded by the application service from the trusted capture store.

The resource requires the `platform-operations` role. The authenticated principal name becomes the actor identifier. Tenant identity is obtained from the host-provided `DeadLetterOperatorTenantContext`, never from a caller-controlled tenant header or request field. The existing application authorization ports still authorize the exact tenant, actor, record, and action.

## Host composition requirements

This is an optional adapter artifact, not a standalone server. The host must provide:
- authentication and role mapping for `platform-operations`;
- a `DeadLetterOperatorTenantContext` implementation that resolves tenant identity from trusted authenticated request context;
- CDI producers/beans for `DeadLetterCaptureInspectionService` and `DeadLetterCaptureReplayService`, composed with the host's authorization ports, capture store, replay store, serializer, and publisher.

Do not expose the endpoint until those host components and the action-level authorization implementations are configured. Missing tenant context fails closed. The adapter does not trust `X-Tenant-ID` or equivalent caller-supplied values.

## Response behavior

- Inspection returns 404 when the capture is absent from the authenticated tenant.
- Replay returns 202 when a new replay is published, 200 when the record was already published, 409 when another replay owns the active lease, and 404 when the tenant-scoped capture is absent.
- Action-level authorization failures return 403; invalid recovery reasons return 400.
- Inspection and replay responses set `Cache-Control: no-store` and `Pragma: no-cache` because inspection includes the original event payload.
- Replay continues through the existing fenced/idempotent application lifecycle and append-only audit store.

## Verification boundary

The adapter has direct resource tests for trusted actor/tenant propagation, missing captures, reason validation, and accepted replay responses. Host-level Quarkus integration tests must additionally prove authentication configuration, role mapping, tenant-context production, CDI composition, and actual HTTP status behavior before a deployment claims the operator API is operational.
