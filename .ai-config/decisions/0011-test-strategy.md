# ADR-0011: Test Strategy – Trust Decomposition

**Status:** Accepted (June 08, 2026) – Updated with outbound port contract tests, acceptance scripts, and structural architecture tests.

## Context

The hexagonal architecture separates web adapters, core (domain/application), and outbound ports. Testing must avoid duplication, give fast feedback, and localise failures. Additionally, user stories must be verified with executable acceptance scripts, and architectural invariants must be enforced mechanically.

## Decision

We adopt **trust decomposition**: each layer is tested with the most appropriate method, integration tests are minimal, **acceptance scripts** (cURL-based) live alongside user stories, and **structural architecture tests** (ArchUnit) enforce hexagonal boundaries and the Open‑Closed Principle.

### Test Layers

1. **Web Adapter (`@WebMvcTest`)** – only happy paths: request mapping, serialisation, headers, status codes. No validation or exception mapping tests.

2. **Global Exception Handler** – pure unit tests (no Spring) verifying each exception maps to correct HTTP status and `ApiError` structure.

3. **Core (Domain / Application)** – pure unit tests (no Spring) covering command validation, use case rules, domain logic.

4. **Outbound Port Contract Tests** – abstract test suite (e.g., `TapEventStoreContractTest`) defining mandatory behaviour (append, fetch, sequence numbers, idempotency, concurrency). Every implementation (in‑memory, JPA, Kafka) extends it.

5. **Integration Tests (`@SpringBootTest`)** – minimal set: one happy path and one example of each critical error (e.g., 404, 409) to prove wiring.

6. **Acceptance Scripts (cURL)** – placed in `user-stories/acceptance/` (e.g., `test-us-01-create-dispenser.sh`). They use only the public API, verify end‑to‑end user story behaviour, and are executed in CI. They are the ultimate specification of a story.

7. **Structural Architecture Tests (ArchUnit)** – two complementary suites:
    - **HexagonalArchitectureTest** – enforces package layering, port naming, framework‑free core, adapter placement, and dependency direction.
    - **OpenClosedTest** – freezes public signatures of stable packages (constructors, method counts, bean counts) using `FreezingArchRule`. Any change to a frozen type breaks the build unless the baseline is intentionally updated.

### Consequence for Existing Code

- No redundant `TapControllerUnhappyPathTest`; validation tested in core, mapping in handler unit tests.
- Outbound implementations extend contract test suite.
- Each user story includes an acceptance script that must pass before the story is considered done.
- Architecture tests run in CI; violations block merging. Baseline updates require an ADR.

## Consequences

**Positive:** No duplication; fast unit tests; clear failure localisation; all outbound adapters satisfy same contract; user stories are mechanically verifiable; architectural invariants are enforced automatically; accidental signature changes are caught immediately.

**Negative:** More test classes; discipline required to keep acceptance scripts deterministic (no sleeps, proper polling); contract tests must be maintained for each new adapter; freezing baselines adds a step for intentional API changes.