# M0-O: Event operator HTTP integration verification

## Objective

Verify the secured dead-letter operator adapter as a running Quarkus REST application, not only by invoking the resource class directly.

## Test boundary

The Quarkus test starts the real REST runtime and CDI container. Test-only CDI producers supply mocked application services and a trusted tenant-context resolver. Quarkus test security supplies authenticated identities and roles. Requests pass through the HTTP stack, role interceptor, resource, exception mappers, and JSON serialization.

This deliberately does not provide a production identity provider, tenant resolver, or service composition. Those remain responsibilities of the host application. The test fixture must never be packaged as production code.

## Coverage

- Authenticated `platform-operations` identity can inspect a capture.
- Authenticated non-operator identity is denied before application services are invoked.
- Actor identity comes from the authenticated principal and tenant comes from the trusted tenant-context port.
- Replay accepts only a recovery reason; payload and event type remain sourced from the capture application service.
- HTTP mapping covers accepted, already-published, active-lease conflict, missing capture, invalid input and authorization failure.
- Inspection and replay responses are marked non-cacheable.
- Missing trusted tenant context fails closed.

## Verification command

From the repository root, using the maintained Core reactor:

```bash
mvn -B -ntp -f core/pom.xml -pl event/event-adapter-rest-quarkus -am -Dtest=DeadLetterOperatorResourceTest,DeadLetterOperatorQuarkusHttpTest -Dsurefire.failIfNoSpecifiedTests=false test
```

## Production integration boundary

A host must still configure its authentication mechanism and role mapping, provide a tenant resolver derived from authenticated context, and compose the application services with real authorization, capture/replay stores, serializer and publisher ports. The Quarkus test proves the adapter's HTTP/security behavior and CDI injection seam; it does not certify a particular host's identity provider or persistence implementation.
