# Finance and Syirkah Ownership Audit

**Date:** 2026-12-28  
**Repository inspected:** [andalus-ai/numou-finance](https://github.com/andalus-ai/numou-finance)  
**Status:** Source/documentation inspection; build and test verification not performed.

## Decision

Keep the existing Syirkah financial ledger capability inside `numou-finance`. Do not create a duplicate `numou-syirkah` repository merely to give it a standalone name.

Finance owns financial agreement terms, capital positions, profit/loss allocation, distribution obligations, liability settlement and Accounting integration. Generic partnership participation and collaboration lifecycle remain in `numou-partnership`; venture, opportunity, deal and social capabilities remain separate.

## Observed repository structure

The root Finance reactor includes `syirkah/`; the Finance BOM manages these artifacts:

- `numou-syirkah-domain`
- `numou-syirkah-application`
- `numou-syirkah-adapter`
- `numou-syirkah-rest`

The module POMs show a layered structure: the domain consumes Foundation and test libraries; application depends on the domain; adapter depends on application and Accounting Domain; REST composes application, adapter and Foundation adapter with Quarkus REST/security wiring.

The Syirkah README documents:
- versioned akad and lifecycle revisions;
- nisbah-based profit allocation and capital-proportional loss rules;
- append-only partner movements and hash-chained close snapshots;
- correction, distribution, liability settlement and liquidation;
- PostgreSQL JDBC repository/unit-of-work, tenant RLS and transactional outbox;
- Accounting journal posting integration and REST endpoints;
- maker-checker governance and audit/reporting operations.

These are documentation and POM observations, not a claim that each behavior is independently verified or production-ready.

## Material findings

1. The Syirkah README contradicts itself: an earlier Known Limits statement says no JDBC repository exists, while later sections describe JDBC repository, unit-of-work, approval and outbox implementations.
2. Sharia rules are described as direct code checks, including a Hanafi-specific mufawadhah rule. Finance's boundary decision requires configurable/versioned interpretations and explicit policy applicability. Each rule needs an inventory of policy seam, effective date, jurisdiction/madhhab scope and human review evidence before behavior is changed.
3. Accounting Domain has a production dependency on `numou-accounting-islamic`. Finance's own boundary decision records this as an open reverse dependency. Inventory imports, tests and consumers before moving orchestration or removing the edge.
4. The Accounting Islamic capability and the dedicated Syirkah ledger both expose Syirkah-related concepts. The exact ownership split between contract versions/business-result front end and ledger akad/capital/partner movements must be mapped, including tables, migrations, APIs and consumers.
5. The Syirkah README currently states a blanket no-salary rule for partners who manage or work in the venture. This must be reviewed against the approved domain reference and configurable policy model; do not silently broaden it into a universal rule. Keep partnership profit entitlements distinct from any separately valid employment/service relationship.
6. No Maven build, tests, CI run, package publication or runtime deployment was performed as part of this inspection.

## Follow-up sequence

1. Inventory Accounting Islamic source, POM dependency graph and all references from Accounting Domain.
2. Inventory Syirkah domain/application/adapter/REST source, migrations, SQL tables and API contracts.
3. Build a responsibility map for contract versioning, business close snapshots, allocation, partner movements, approval, journal posting and settlement.
4. Identify duplicate or competing state owners and propose a compatibility-preserving consolidation plan.
5. Reconcile contradictory README claims and align Sharia rules with explicit versioned policy configuration without deleting existing source behavior.
6. Run the Finance reactor's prescribed Maven verification in a clean checkout with the required shared parent/Foundation artifacts and PostgreSQL integration environment; report environment blockers separately.

## Boundaries

- Finance remains the sole ledger/accounting/payment execution owner.
- `numou-partnership` owns generic partnership relationships, contextual participation and collaboration arrangements.
- `numou-venture` owns venture identity/lifecycle.
- `numou-deal` owns deal room and negotiation progression; a deal is not a contract.
- `numou-contract` owns generic agreement lifecycle once its repository boundary is audited.
- `numou-business-closing` owns generic business close orchestration; Finance owns ledger close/posting; Syirkah owns its agreement-specific allocation and partner settlement decisions.
- `numou-sharia` is a cross-domain policy/review capability, not a second ledger or accounting engine.
