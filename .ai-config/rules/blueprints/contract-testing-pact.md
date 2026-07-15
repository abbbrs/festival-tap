# Contract Testing with Pact - Blueprint

## Purpose (What and Why)
Define the rules for consumer-driven contract testing using Pact. This ensures that the frontend (Angular) and backend (Spring Boot) agree on the API contract without coupling tests to implementation details.
Why do we need this? It replaces heavy, flaky end-to-end environments with fast, unit-like tests. It focuses exclusively on the boundary—verifying the controller understands the request and formats the response correctly—without triggering or validating downstream business logic.
Crucially, it enables "API Design-First" development: teams can work in parallel, and the backend is unblocked even if the frontend UI does not exist yet.

## The Testing Pyramid (Where Contract Tests Fit)
Contract testing does not completely replace End-to-End (E2E) testing. Instead, it harmonizes our testing pyramid by drastically reducing the sheer volume of E2E tests required. By pushing UI-to-API boundary checks down into the fast, isolated Contract tier, we reserve heavy E2E tests strictly for a few critical, cross-system user journeys.
```text
          /    \
         / E2E  \       <-- E2E: Very few, slow. Tests full system health and infrastructure wiring.
        / ------ \
       / Contract \     <-- Contract: Fast. Guarantees UI and API agree on data shape. Prevents integration bugs.
      / ---------- \
     / Integration  \   <-- Integration: Medium. Validates backend talks correctly to DBs or Kafka.
    / -------------- \
   /      Unit        \ <-- Unit: High volume, lightning fast. Tests exhaustive business logic and edge cases.
   --------------------
```

- Exhaustive logic permutations belong in Unit tests.
- Internal infrastructure connections belong in Integration tests.
- API boundary agreements belong in Contract tests.
- Only core, cross-system workflows belong in E2E tests.

## The Mechanism (How it Works)
1. The Consumer (Angular) explicitly defines exactly what data it needs and expects to receive.
2. Pact records these expectations into a machine-readable JSON contract.
3. The Provider (Spring Boot) pulls that JSON contract and replays it against its real endpoints. If the backend renames or removes a field that the frontend relies on, the provider build fails immediately.

## Scope
- Consumer tests: Angular (using @pact-foundation/pact).
- Provider tests: Spring Boot (using pact-jvm-provider-spring).
- Applies to all REST endpoints in /api/v1 that are actively consumed by the Angular frontend. (Note: Only test what you actually use. If an endpoint returns 10 fields but the UI only needs 3, the contract must only assert those 3 fields, allowing the backend to safely evolve the rest).

## Core Content

### Consumer Tests (Angular)
- Written in the frontend module.
- Use Pact DSL to define expected requests and responses.
- Can and should be written BEFORE the frontend UI exists. Consumer tests act as the explicit requirement for the backend, driving the API design based on what the UI will actually need.
- WARNING: Avoid the "Provider-Driven" trap. Backend developers must not write the consumer contract based on what is convenient for the database. The contract must always be written from the perspective of the consumer's needs.
- Define contracts for the structural shape of the data (e.g., "200 OK" and "400 Bad Request" formats). Exhaustive business logic permutations belong in backend unit tests, not in the contract.
- Generate pact files (JSON) to be published to the local target directory for monorepo verification.
- Must not depend on backend implementation; focus entirely on the API contract.

### Provider Tests (Spring Boot)
- Use @SpringBootTest with a test profile to start a lightweight, isolated web context.
- NEVER run as an E2E test. Use an in-memory database or a localized Testcontainer. Completely mock out any external API calls your backend might make to other microservices.
- Inject core use cases (inbound ports) to set up test states.
- Never manipulate repositories or stores directly - use business logic (e.g., TapCreationUseCase, TapEventIngressUseCase) to prepare data.
- Verify pact files against the real, but isolated, controller responses.

### State Setup
- Each @State method must prepare the system using the application's own public interfaces (use cases), not by bypassing them.
- Avoid complex E2E database seeding scripts. Programmatically inject the exact state needed into the isolated context.
- This ensures tests remain valid when persistence implementation changes (e.g., migrating from in-memory to JPA to Kafka).

## Enforcement
- CI pipelines must run both consumer and provider tests on every build.
- Contracts are version-tracked natively within the repository structure to prevent feature branches from disrupting baseline validation.
- Provider verification must pass cleanly before merging any changes to the backend.

## Architectural Roadmap: Infrastructure Evolution (The Pact Broker Route)
The Pact Broker is a central web application and HTTP API that acts as an integrated repository for contract files and verification results. It manages compatibility matrices, enables safe canary releases, and allows decoupled pipelines to safely query whether a specific consumer version can deploy against a specific provider version.

To maintain strict alignment with Manifesto Principle 19 ("Complexity is a Liability; Simplicity is a Feature"), we implement a staged rollout strategy:

### Stage-1: Monorepo local file approach (Current MVP)
- Strategy: Frontend and backend live together in a single repository. The consumer stores generated contracts in a local folder (e.g., via a target pacts/ directory), and the provider reads directly from it using native filesystem annotations like @PactFolder("pacts").
- Rationale: Requires zero extra infrastructure, eliminates external network dependencies in CI, and avoids the operational overhead of managing an external PostgreSQL instance, application container, and network authentication.

### Stage-2 / Stage-3: Centralized Pact Broker Integration
- Strategy: Migrate validation from local file paths to a fully hosted or self-hosted Pact Broker instance.
- Triggers for Migration:
    1. When frontend and backend CI pipelines become completely decoupled (running on entirely separate schedules or split into separate code repositories).
    2. When the architecture expands to include multiple consumers (e.g., adding a mobile application) or multiple independent providers across a broader microservices ecosystem.

For the Stage-1 MVP, we intentionally reject the premature optimization of a broker, keeping our ecosystem lean, fast, and entirely self-contained.

## Relationship to Manifesto
- Implements Principle 9 (Two-Track Development - acceptance scripts) at the API contract level.
- Supports Principle 14 (Persistence-Agnostic Reliability) by not coupling to storage.
- Follows Principle 19 (Simplicity - no unnecessary complexity) by using a standard tool and choosing a staged infrastructure roadmap.

## References
- Pact documentation (https://docs.pact.io)
- ADR-0011 (Test Strategy)