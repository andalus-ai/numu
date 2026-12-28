# Numou Capability Catalog

This directory contains the canonical discovery registry for selected Numou platform and business capabilities.

## Files

- [capabilities.json](capabilities.json) — machine-readable capability registrations, repository links, ownership summaries, dependencies and maturity evidence.
- [capabilities.schema.json](capabilities.schema.json) — JSON Schema for validating the registry.
- [Finance and Syirkah Ownership Audit](https://github.com/andalus-ai/numou-finance/blob/fix/syirkah-islamic-adapter-dependency/docs/architecture/SYIRKAH-ISLAMIC-FINANCE-OWNERSHIP-AUDIT.md) — source-level module boundaries, dependency correction and open compatibility/migration findings.

## Authority and scope

- The catalog answers **what capability/repository is registered and what has been observed about its maturity**.
- [Domain Capability Matrix](../architecture/DOMAIN-CAPABILITY-MATRIX.md) remains authoritative for domain ownership, non-ownership, cross-capability boundaries and migration decisions.
- [Core AGENTS.md](../../AGENTS.md) governs contribution, architecture and verification policy.
- A catalog dependency is an architectural relationship, not permission to import another repository's internal classes or persistence model.
- Repository existence, architecture documents, source presence, a successful local build, published artifacts and accepted consumer migration are separate evidence states. Never collapse them into one "ready" flag.

## Registration rules

1. Every capability has one stable, unique kebab-case `id` and one canonical repository.
2. Register a capability before implementation or source extraction begins.
3. Define ownership and explicit non-ownership in the Domain Capability Matrix and the capability repository's architecture documents.
4. Declare dependencies only on documented public contracts. Avoid cycles; Core must not depend on business capabilities.
5. Update implementation and migration status only when evidence exists. Record build/test evidence in CI or milestone documentation rather than treating the catalog as a test report.
6. Do not create a new repository or capability merely to give a product a separate name. Split only when the domain invariants and lifecycle justify an independently owned capability.
7. Capability-owned error catalogs remain with their capability; the Core catalog is a discovery/validation mechanism, not a central owner of domain semantics.
8. Keep industry, jurisdictional, regulatory and religious policies optional and versioned unless the capability's explicitly approved domain semantics require otherwise.

## Validation

A change to `capabilities.json` must parse as JSON and validate against `capabilities.schema.json`. Run `python3 tools/verify-capability-catalog.py`; the Core CI workflow enforces the same check. The registry currently records selected capability groups; it does not claim to be a complete inventory of every repository in the organization. Expand it deliberately and reconcile it with the Domain Capability Matrix.
