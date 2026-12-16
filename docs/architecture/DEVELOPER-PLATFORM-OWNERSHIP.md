# Developer Platform Ownership and Build Boundary

- **Snapshot:** 2026-12-16
- **Repository:** `andalus-ai/numu`
- **Milestone:** M4 — Developer Platform reactor reconciliation
- **Status:** No local executable Maven module is currently owned by this directory.

## 1. Current repository evidence

The live `developer-platform/` tree contains only:

```text
developer-platform/
└── developer-api-catalog-postgres-adapter/
    └── ARTIFACT-RECONCILIATION-M5L.md
```

There is no `developer-platform/pom.xml`, no adapter source tree, and no local Java module to aggregate. The M5l document is a capability milestone specification, not an implementation module.

The former `.github/workflows/developer-platform.yml` attempted to:

- install `core/framework` parent and foundation POMs that no longer exist;
- build Cache API, Identity application and Document Storage SPI from unrelated repository paths that are not present here;
- execute `mvn -f developer-platform/pom.xml verify` despite the missing aggregator.

Those steps cannot establish a valid local Developer Platform build and incorrectly couple this repository's CI to source paths owned elsewhere.

## 2. Ownership decisions

| Concern | Canonical owner | Boundary |
|---|---|---|
| Agent tool discovery contracts and application use cases | Developer Platform capability | Transport-neutral discovery and visibility; invocation is re-authorized by the owning application service |
| Developer API Catalog product/version and artifact lifecycle | Developer Platform capability | Owns catalog metadata, lifecycle policy, reconciliation findings and operator decisions |
| API artifact bytes, provider credentials, encryption and object versioning | Document Storage capability | Sole owner of storage provider operations and object bytes |
| Cache API and cache provider implementation | Core Cache capability | Shared platform infrastructure; not a Developer Platform source copy |
| Identity application contracts | Identity capability repository | Trusted actor/tenant identity comes from verified execution context |
| Workflow/runtime hosting | Owning Core or capability runtime | Developer Platform does not vendor another repository's runtime modules |

These are ownership boundaries, not a declaration that every capability is already migrated or published. Check the owning repository's release and consumer evidence before depending on an artifact.

## 3. Maven and CI policy

Do not create an empty `developer-platform/pom.xml` just to satisfy a workflow.

A Maven aggregator is justified when this repository contains at least one cohesive, buildable module with:
- a stable GAV and declared parent;
- explicit compile/runtime/test dependencies;
- a clear module owner and release lifecycle;
- tests and a clean-checkout build command;
- a CI entry point that builds only modules in this repository.

Until then:
- do not run Maven install commands against paths from other repositories;
- do not install local snapshots to make cross-repository builds pass;
- do not make Core depend on Developer Platform;
- validate each capability in its own repository and publish versioned contracts;
- keep cross-repository compatibility evidence in the capability migration inventory.

## 4. M5l — API artifact reconciliation boundary

The existing `ARTIFACT-RECONCILIATION-M5L.md` remains a proposed milestone specification. It correctly places object bytes and storage-specific operations in Document Storage, while Developer API Catalog owns artifact identity, lifecycle metadata, reconciliation findings and operator decisions.

Before implementing the storage inventory adapter, inspect the published Document Storage contract. If bounded tenant-scoped inventory and immutable metadata lookup are absent, add them in Document Storage first. Do not introduce an S3/RustFS SDK into catalog domain/application code or bypass the storage capability.

M5l remains read-only: findings cannot mutate artifact lifecycle state or delete/overwrite storage objects. Its acceptance criteria require tenant isolation, bounded/resumable/idempotent scans, durable findings, operator attribution and contract/integration tests.

## 5. Agent Integration placement

Agent Integration is developer-facing application functionality, not generic Core Integration infrastructure. Its current source is temporarily staged under `common/agent-integration` because this repository does not yet contain a working Developer Platform module/reactor.

Relocate it here only when:
1. this repository has an actual owning Maven module and parent path;
2. public package/API and GAV migration are defined;
3. its source/test manifest is reconciled with the staged source;
4. capability selection is bound to trusted runtime composition;
5. clean-checkout build and tests pass here;
6. consumers are migrated and no duplicate implementation remains.

Do not copy source into this directory while leaving the original implementation active.

## 6. CI policy

The stale Developer Platform Maven workflow has been removed. There is no local code to compile or test at this stage. When the first implementation module is added, introduce CI alongside it and build that module from a clean checkout. Until then, the Core/Common Maven validation workflow must not pretend to validate Developer Platform.

## 7. Exit criteria for M4

- [x] Enumerate the live Developer Platform tree.
- [x] Confirm no local Maven aggregator or Java module exists.
- [x] Identify all stale workflow paths and cross-repository build assumptions.
- [x] Record capability ownership boundaries and M5l safety constraints.
- [x] Remove the invalid local Maven workflow.
- [ ] Add a real Developer Platform module and its CI only when implementation is committed.
- [ ] Move Agent Integration only after its module, dependencies, GAV and consumers are reconciled.
