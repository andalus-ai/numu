# Numou Agent Integration — Application Contracts

This module contains transport-neutral application contracts for exposing enabled Numou capabilities to authorized agents.

## Current scope

- Verified caller context (`AgentExecutionContext`).
- Declarative tool metadata (`AgentToolDescriptor`).
- Capability-owned tool provider and application capability-selection ports.
- Capability-aware catalog filtering by the tenant's selected application capability set.
- Authorization-filtered, deterministic tool discovery.
- Authorized tool description and discoverable capability listing.
- Unit tests for capability filtering, authorization, deterministic ordering, caller context and approval metadata.

## Ownership and security

This is an agent/developer-platform application capability, not a generic Core integration primitive. It is temporarily retained at this source path until the Developer Platform reactor and its current registry/catalog work have a verified, coherent build boundary. Do not add it to the Core Integration reactor.

This module does not implement an MCP transport, authentication adapter, persistence adapter, or business operation. Those belong at integration/runtime edges.

The host must construct `AgentExecutionContext` from verified authentication and authorization context. Never construct tenant or actor identity from tool arguments.

Discovery, listing and description are visibility operations, not authorization to execute. Every tool invocation must independently authorize the operation at the owning Numou application service. Mutating and administrative descriptors are required to declare approval.

Capability listing is derived only from capabilities that have at least one enabled tool visible to the caller; it is not a complete application capability inventory. Tool descriptors are metadata only and must not contain executable code or secrets.

## Build and test

The module uses the repository's shared Java 21 Maven parent at `core/parent/pom.xml`. From the repository root:

```bash
mvn -B -ntp -f common/agent-integration/numou-agent-integration-application/pom.xml test
```

The parent is resolved through a tracked relative path; no locally installed framework snapshot is required. CI runs this command for pull requests that change Common or the reactor-validation workflow.

## Next

Move this module into a real Developer Platform reactor only after that reactor's aggregator, API catalog dependencies, and CI entry point are reconciled. Then bind the capability-selection port to the actual runtime composition and add an authenticated read-only HTTP/MCP transport adapter after inspecting supported server and authentication APIs.

Do not expose finance transaction querying until an appropriate tenant-scoped application-service query port exists; the inspected accounting `TransactionPort` does not provide a general paginated transaction-list contract.
