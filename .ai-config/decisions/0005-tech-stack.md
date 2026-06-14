# ADR-0005: Technology Stack Selection Across Three Evolutionary Stages

**Status:** Accepted (June 07, 2026) – Updated to reflect Stage‑1 MVP implementation.

## Context

The beer tap dispenser system must transition from a localized single-node simulation into a resilient, highly distributed IoT asset tracking network. To maximize velocity during the initial phases, we guard against premature optimization and accidental infrastructure complexity. We require an evolutionary approach that allows us to build and verify business invariants with zero friction, while ensuring the architecture can swap underlying infrastructure components seamlessly when scaling demands it.

## Decision

We select a contract‑first technical stack centered on the Java 21 ecosystem, utilizing explicit interface boundaries (Hexagonal Ports) to defer infrastructure dependencies until strictly necessary. The stack evolves through three distinct phases.

### Stage 1: Pure In‑Memory Simulation Layer ("La fête aux frais de la Princesse")

The sole focus of this stage is rapid functional verification, domain rule correctness, and absolute minimum infrastructure overhead. No physical database or local container setups are permitted.

- **Runtime Environment:** Java 21 LTS (pattern matching, records for immutable events)
- **Application Framework:** Spring Boot 4.x (used only for DI and configuration management)
- **Data Storage:** Ephemeral, thread‑safe JVM memory structures (`ConcurrentHashMap`, `AtomicLong`, `CopyOnWriteArrayList`). No external database.
- **Event Storage:** Append‑only in‑memory event store (`InMemoryTapEventStore`). No active messaging bus. Read side (spending reports) queries the store directly.
- **Frontend:** Angular 19 standalone application with:
  - Public bar view (tap list, real‑time volume tracking, auto‑close at 0.15 L)
  - Admin dashboard (create taps, view spending reports)
- **Authentication:** Basic authentication (hardcoded `admin`/`admax`) for admin endpoints; public endpoints unrestricted.
- **Infrastructure Footprint:** Zero. No Docker, no OrbStack, no database containers.
- **Client Interface:** REST API (OpenAPI 3.0) with JSON validation.
- **Spring Profile:** `stage-1`

### Stage 2: Distributed & Persistent Production Ecosystem ("L'addition s'il vous plaît")

Once the core domain rules are locked down, we shift to scaling across a multi‑server festival network, capturing physical hardware telemetry, and introducing durable persistence.

- **Core Runtime & Framework:** Java 21 and Spring Boot 4.x unchanged (validates decoupling)
- **Durable Persistence Engine:** PostgreSQL (append‑only event ledger with compound indexes)
- **Local Containerization:** OrbStack (lightweight containers for PostgreSQL and Kafka)
- **Distributed Message Broker:** Apache Kafka. Replaces the in‑memory event store with a Kafka‑backed persistent store. Events are published to a topic (keyed by `tapId`) for durability and distribution. A materialised view (PostgreSQL) serves queries.
- **Idempotency:** Handled by Kafka’s idempotent producer and unique event IDs.
- **Hardware Integration:** MQTT‑to‑Kafka bridge ingests physical tap telemetry.
- **Spring Profile:** `stage-2`

### Stage 3: Cloud Scale, Automation, and Observability

The final phase focuses on production hardening, automated deployment, and high‑fidelity visibility.

- **Cloud Infrastructure:** Managed Kubernetes clusters (horizontal autoscaling, self‑healing)
- **Observability (Additive):**
  - Metrics: Micrometer
  - Storage: Prometheus (active pour volumes, concurrent open taps, consumer lag)
  - Visualization: Grafana dashboards
- **CI/CD:** Automated pipelines enforcing TDD and architecture guardrails (ArchUnit)
- **Spring Profile:** `stage-3`

## Consequences

### Positive

- **Rational Engineering Velocity:** Stage‑1 has zero infrastructure overhead; developers focus on business invariants.
- **Sub‑Second Test Feedback Loops:** Stage‑1 integration tests run entirely in‑memory, starting in milliseconds.
- **Absolute Domain Invariance:** The core remains untouched when moving from in‑memory to PostgreSQL/Kafka.
- **Leaky Abstraction Prevention:** Early in‑memory implementation exposes database assumptions, keeping ports pure.

### Negative

- **Configuration Discipline:** Strict management of Spring profiles (`stage-1`, `stage-2`, `stage-3`) required.
- **Infrastructure Ring Mapping:** Stage‑2 requires writing a JPA repository layer and schema migration (domain unchanged).
- **No Active Messaging in Stage‑1:** Cross‑service notifications are not yet supported; they will be added in Stage‑2 via Kafka.