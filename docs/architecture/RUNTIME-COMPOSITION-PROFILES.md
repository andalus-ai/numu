# Runtime composition profiles

The Core runtime accepts three explicit deployment topology profiles. They select the host's deployment intent; they do not alter capability domain rules, discover classes, or create network adapters automatically.

| Profile | Intended topology | Composition responsibility |
| --- | --- | --- |
| `standalone` | One focused application or capability host | Register only the trusted providers required by that application |
| `modular-monolith` | Multiple capabilities in one process | Register in-process providers and preserve capability contracts and lifecycle boundaries |
| `distributed-service` | A separately deployed service | Register providers backed by the intended versioned transport/API adapters; the runtime does not infer endpoints |

All profiles use the same application manifest, capability resolver, dependency ordering, trusted runtime catalog, and lifecycle host. Deployment topology changes provider registrations and adapters, not the business implementation.

## Configuration

```properties
numou.runtime.application-id=accounting
numou.runtime.profile=standalone
# Optional capabilities to include, in addition to all required capabilities:
numou.runtime.capabilities=ledger,reporting
```

Equivalent environment variables are supported:

```bash
NUMOU_RUNTIME_APPLICATION_ID=accounting
NUMOU_RUNTIME_PROFILE=modular-monolith
NUMOU_RUNTIME_CAPABILITIES=ledger,reporting
```

Capability selection is deliberately constrained by the trusted application manifest:

- Every required manifest capability is always included and cannot be disabled by deployment configuration.
- When `numou.runtime.capabilities` is absent, the manifest's optional capabilities retain their existing behavior and are all eligible for resolution.
- When it is present, only the listed optional capabilities are eligible. An explicitly empty value disables all optional capabilities.
- A selected ID that is not declared as required or optional in the manifest fails bootstrap.
- Duplicate or blank IDs and unknown profile names fail configuration parsing.
- The existing resolver still validates provider uniqueness, contract-version ranges, transitive dependencies, and dependency cycles before any runtime starts.

## Trusted adapter registration

The application composition root owns the provider catalog:

- Standalone and modular-monolith hosts normally register local capability implementations.
- Distributed-service hosts register transport-backed adapters that implement the same public capability contracts.
- Runtime configuration selects only manifest-declared capabilities; it cannot load Java classes, plugin artifacts, endpoints, or executable factories from untrusted configuration.

The runtime host starts providers in dependency order and rolls back partial startup in reverse order. It stops providers in reverse order. Product launchers remain responsible for HTTP servers, dependency injection, credentials, secrets, service discovery, and transport configuration.

## Verification

The `Runtime Platform Verification` workflow runs the real Core runtime Maven reactor with `-pl runtime -am verify` for runtime/plugin changes on pull requests and pushes to `main`. Tests cover profile parsing, environment overrides, explicit optional-capability selection, required-capability retention, and fail-closed rejection of undeclared selections.
