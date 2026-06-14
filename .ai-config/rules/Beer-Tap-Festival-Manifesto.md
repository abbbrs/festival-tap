# Beer Tap Dispenser – Project Manifesto (v1)

This Manifesto is the supreme governing document of the Beer Tap Dispenser project.
Hierarchy: Manifesto → Blueprints → Code, Tests & Docs.

Binding nature:
- Every developer, human or AI, must comply.
- Disagreements are resolved by referring to this document and its blueprints.
- The Manifesto evolves through debriefings and new feature requirements (Principle 2).

## I. Foundation – Governance, Evolution & Enforcement

### 1. Top‑Down Governance: Manifesto → Blueprints → Code
The system is governed by a strict hierarchy:
1. Manifesto – the “why”.
2. Blueprints (in `.ai-config/rules/blueprints/`) – the “how”.
3. Code, Tests & Docs – the “what”.

No implementation may contradict a blueprint; no blueprint may contradict the Manifesto.
> *Governance is not overhead – it is the foundation that makes everything else reliable.*

### 2. Continuous Evolution: Debriefings & New Features Drive Change
- After every significant incident, a root‑cause analysis proposes specific blueprint or Manifesto changes.
- New feature requirements trigger a gap analysis; the Manifesto is updated before production code is written.

Goal: turn learnings into permanent, enforceable rules.
> *A bug that happens twice is a process failure. A feature that introduces chaos is a design failure. Both are prevented by continuous evolution.*

### 3. Dual Control: Automated Gate + AI‑Assisted Human Review
Every principle is guarded by:
1. Automated tests (ArchUnit, lint scripts) that fail the build on violation.
2. A code‑review checklist entry that the reviewer must verify.
> *A rule without automation is a burden; a rule without review is a blind spot.*

## II. Architecture & Core Design

### 4. Architecture is Code – Verified by Automated Tests
Package structure, dependency direction, and hexagonal layout are mechanically enforced by ArchUnit (backend) and ESLint/dependency‑cruiser (frontend).
> *Without mechanical enforcement, architecture is merely drifting intent.*

### 5. Keep the Core Completely Framework‑Free
Domain code contains zero imports from Spring, JPA, Kafka, or Angular services. 
Messaging is an outbound port; the core knows only its own interface, not the broker.
> *The domain is the asset; the framework is just a delivery mechanism.*

### 6. Tactical Defensive Patterns & State Safety
- All domain objects are immutable (Java records, TypeScript `readonly`).
- Use static factories, never public constructors.
- Defensive copy at boundaries.
- Kafka events for the same dispenser share a consistent key.
- State mutations are atomic and delegated to adapters.
> *If you need to change something, return a new copy. Trust no external data boundary.*

### 7. Open‑Closed Principle (Freeze Reviewed Code)
Existing, tested code is closed for modification. New behaviour is added via new classes/interfaces, never by altering existing signatures. Changing frozen code requires a documented, reviewed justification.
> *Add, don’t alter; modification is risk.*

### 8. Explicit Error Ownership (No‑Null Policy)
Never return `null` across a port boundary. Use `Optional<T>` or union types. Static analysis forbids `null` returns and silent catch blocks.
> *Absence is a state, not a mistake.*

## III. Development Workflow – The Converging Tracks

### 9. Two‑Track Development: Every Story Produces Tested Code AND an Acceptance Script
1. Implementation track: User Story → Use Cases → Ports & Adapters → tested code (test‑first).
2. Acceptance track: User Story → Acceptance Criteria → executable Shell script.

A story is “done” only when both tracks pass.
> *Code proves it works; acceptance scripts prove it matters. Done requires both.*

### 10. The Acceptance Script is the Ultimate Specification
- Stored alongside user stories (e.g., `user‑stories/<feature>/test‑us‑<feature>.sh`).
- Deterministic, no fixed sleeps, uses health endpoints or DB queries, traps for cleanup.
- Must contain a header comment describing what it verifies, which story it belongs to, and prerequisites.
> *The specification bridges business intent to technical realization. No bridge gives no value.*

### 11. User Stories Live with the Code
All user stories, charters, and acceptance scripts reside under `user‑stories/` in the repository, versioned with the code.
> *The repository is the vessel of truth. Stories and code are moving together.*

### 12. Local Environment Parity
A single `start-infra.sh` script launches the same infrastructure (database, Kafka, local LLM) used in CI and production, via containers. Infrastructure config is versioned and applied idempotently.
> *The container’s promise is “same familiar earth beneath any cloud”.*

## IV. Testing & Reliability

### 13. Tests Are First‑Class Artefacts – Test‑First Is Mandatory
- Write tests first; they are the executable specification.
- Pyramid: pure unit tests (domain), wiring tests (`@WebMvcTest`, `@EmbeddedKafka`), concurrency tests.
- Tests are reviewed as rigorously as production code.
> *Tests are the executable specification. Write them first, to guide development.*

### 14. Persistence-Agnostic Reliability & Distributed Guarantees
- Every inbound port is idempotent.
- Optimistic locking for data mutations.
- Every Kafka consumer has a dead‑letter strategy and an integration test proving idempotency under load.
> *Assume nothing, verify everything, and never let a poison message block the stream.*

## V. Documentation & Contracts

### 15. Documentation & Schema Contracts – The Source of Truth
- Kafka events are governed by versioned schemas in `shared‑contracts/`.
- API contracts (`swagger.yaml`) are the source of truth; DTOs are generated.
- Public interfaces carry Javadoc/TSDoc with hexagonal role and business risk.
- Architecture Decision Records (ADRs) are stored in `.ai-config/decisions/`.
> *Documents capture business intent. Missing documentation is missing functionality.*

### 16. The “Smart / Dumb” Boundary (UI Strategy)
- Dumb components: receive data via `@Input()`, emit events via `@Output()`, no services injected.
- Smart components: inject services, manage data streams, and pass data down.
- Change detection is OnPush.
> *Presentation is a function of data, not a side‑effect manager.*

## VI. Operations & Observability

### 17. Observability, Logging & Health Checks
- Structured logging with correlation IDs; no secrets/PII in logs.
- Health endpoints are plain `@RestController` beans on loopback – no Actuator.
- Every outbound port exposes metrics; every inbound adapter has a health check.
> *A system that doesn’t report its state is a black box no one can trust.*

## VII. Process & Continuous Improvement

### 18. Green‑Forward Feature Decomposition – Order Matters
Every feature is decomposed into small steps that keep the build green:
| Step | What happens |
|------|--------------|
| 0. | Write acceptance script (must fail). |
| 1. | Domain classes + pure unit tests. |
| 2. | Port interfaces (compile only). |
| 3. | Core service + unit tests (mocks). |
| 4. | Adapters + unit tests; wire now. |
| 5. | Controller / listener + integration test. |
| 6. | Concurrency tests. |
| 7. | Acceptance script passes. |

A red commit anywhere stops the line.
> *Decompose wisely, order carefully. Green steps are earned, not hoped for.*

### 19. Complexity is a Liability; Simplicity is a Feature
- No technology is added without a clear, documented purpose.
- Prefer a single locking mechanism over custom concurrency.
- A simple `@RestController` over Actuator.
> *Every line of code is a liability; every architectural shortcut is a debt.*

## VIII. Full-Lifecycle AI Engineering

### 20. AI as the Catalyst for Full-Lifecycle Ownership
AI‑assisted development enables developers to work across the entire stack. Structural uniformity makes AI output predictable and correct.
> *When the architecture is explicit and mechanical, AI elevates the developer from a specialist to a full‑lifecycle engineer.*

### 21. Uniformity over Variety – Simplify Decisions
For any recurring task, the team picks one pattern and enforces it everywhere. Minor boilerplate is acceptable; mental confusion is not.
> *One way over many; boilerplate is cheap, mental confusion is expensive.*

---

*This manifesto is a living document governed by its first three principles.*
