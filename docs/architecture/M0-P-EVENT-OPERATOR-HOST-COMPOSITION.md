# M0-P — Real Event operator host composition contract

## Objective

Prove that a host can compose the optional Quarkus operator transport with the real Event application services and explicit infrastructure/security ports, without mocking the application services or introducing a dependency from Event domain/application into Quarkus.

## Composition boundary

The production host owns the composition root. It must:

1. Configure authentication and map the authenticated operator to the `platform-operations` role.
2. Provide `DeadLetterOperatorTenantContext` from trusted authenticated request context; never derive tenant identity from a request header or body.
3. Construct `DeadLetterCaptureInspectionService` with a deny-by-default `DeadLetterCaptureInspectionAuthorizationPort` and tenant-scoped `DeadLetterCaptureStorePort`.
4. Construct `DeadLetterReplayService` with a deny-by-default `DeadLetterReplayAuthorizationPort`, durable fenced `DeadLetterReplayStorePort`, serializer, and publisher.
5. Construct `DeadLetterCaptureReplayService` with the same capture store and the configured replay service. This preserves the authorization-before-lookup path and the immutable capture payload.
6. Expose the services to `DeadLetterOperatorResource` through the host's CDI composition. Do not ship permissive authorization implementations or in-memory stores in production.

## Implementation evidence

`DeadLetterOperatorHostCompositionTest` constructs the actual application services and wires them to explicit test ports before invoking the REST resource. It verifies:

- the authenticated principal is forwarded as the actor and the trusted tenant context is forwarded as the tenant;
- inspection authorization runs before tenant-scoped capture lookup;
- capture-backed replay authorization runs before lookup;
- a missing tenant-scoped capture returns 404 and cannot acquire a replay claim or publish;
- the host composition uses the same capture store for inspection and replay.

M0-O separately exercises the real Quarkus HTTP/CDI runtime, role interceptor, JSON mapping, exception mapping, and response headers. The two test layers are complementary: this milestone proves application-service composition; M0-O proves the HTTP/security transport boundary.

## Verification

From the repository root:

```bash
mvn -B -ntp -f core/pom.xml -pl event/event-adapter-rest-quarkus -am \
  -Dtest=DeadLetterOperatorResourceTest,DeadLetterOperatorQuarkusHttpTest,DeadLetterOperatorHostCompositionTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

## Explicit limitations

This is a reusable composition contract and test pattern, not a production identity provider, tenant resolver, authorization policy, or persistence implementation. A deploying host must supply and independently verify those components. The in-memory capture store and failing replay/publisher test doubles exist only inside test sources.
