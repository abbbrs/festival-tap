# ADR-0008: Automated Pipeline and Multi‑Stage Deployment

**Status:** Accepted (June 07, 2026) – Updated for Stage‑1 MVP.

## Context

To maintain architectural guardrails across evolutionary stages, the build and deployment process must be automated and deterministic. Uncontrolled commits, environmental drift, or manual steps introduce risks of design erosion, broken contracts, and failed migrations. A CI/CD pipeline enforces rules early and guarantees environment parity.

## Decision

We implement a declarative CI/CD pipeline (e.g., GitHub Actions) with three quality gates and three deployment environments matching the project stages.

### Quality Gates (Sequential)

1. **Compilation & Contract** – Compiles the code, verifies OpenAPI schema, runs OpenAPI generator, checks for banned dependencies (e.g., Jackson 2).
2. **Unit & Architecture Tests** – Executes all unit tests and ArchUnit rules (hexagonal boundaries, naming conventions, etc.).
3. **Containerised Integration Tests** – Spins up required infrastructure (PostgreSQL, Kafka) using Testcontainers and validates end‑to‑end behaviour (concurrency, idempotency, reporting).

### Deployment Environments

| Environment | Platform | Spring Profile | Infrastructure |
|-------------|----------|----------------|----------------|
| Local‑Dev (Stage‑1 parity) | Local (OrbStack/Docker) | `stage-1` | In‑memory stores, no external broker |
| Staging (Stage‑2 parity) | Kubernetes test namespace | `stage-2` | PostgreSQL + Kafka containers |
| Production (Stage‑3 cloud) | Managed Kubernetes | `stage-2,stage-3` | Cloud Kafka, PostgreSQL, Prometheus, Grafana |

### Pipeline Behaviour

- Every push to `main` or pull request triggers the full quality gates.
- On successful build, a container image is created and deployed to the staging environment.
- Production deployment is manual or triggered after staging verification (not detailed here).

## Consequences

### Positive

- Architectural violations and contract breaks are caught immediately, before merging.
- Environment parity reduces “works on my machine” problems.
- Adding Stage‑2 components (Kafka, PostgreSQL) does not require changing the core logic; only swapping adapters.

### Negative

- Running containerised integration tests (PostgreSQL, Kafka) consumes more CI resources and time.
- Pipeline configuration must be kept in sync with evolving profiles and infrastructure scripts.