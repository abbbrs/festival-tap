# ADR-0003: Architectural Approach – Modular Monolith with Event‑Sourced Core

**Status:** Accepted (June 07, 2026) – Updated to reflect Stage‑1 MVP implementation.

## Context

The Beer Tap Dispenser project is planned across three evolutionary stages:

1. **Stage 1, "La fête aux frais de la Princesse" (MVP):** Free‑pour tracking, REST API, Angular frontend, in‑memory event store.
2. **Stage 2, "L'addition s'il vous plaît":** Contactless payments, Kafka‑driven persistent event store, real‑time dashboards, MQTT bridge for hardware.
3. **Stage 3, "L'intelligence au fût":** Local LLM integration (Spring AI) for predictive scheduling, multilingual support, natural language admin assistance.

The system must support rapid development and simple deployment for the MVP while allowing incremental addition of distributed, high‑throughput elements (Kafka, hardware telemetry, AI) without destabilising existing capabilities.

## Analysis

### Load and Scalability
A festival with 20,000 attendees and 50 taps generates about 200‑400 concurrent API requests per second at peak. A single Java 21 / Spring Boot 4 instance can handle this comfortably. True scalability concerns are:
- **Persistence**: Database can be scaled separately (append‑optimised).
- **Cognitive processing**: LLM inference is CPU‑bound and must be isolated from request threads.
- **Streaming**: Kafka provides durability, replayability, and unified ingestion for divergent inputs (hardware, payments, UI).

### Change Isolation via Ports
Hexagonal architecture (ports and adapters) ensures that Stage‑2 and Stage‑3 infrastructure can be added without modifying the core. The core depends only on abstract ports; whether a command comes from an Angular UI or a physical flow meter, the core sees the same business fact.

### Invariant Event Storage Strategy
Every state change (tap open/close) is stored as an immutable event in an **append‑only event store**. This provides:
- Full auditability and replayability.
- Idempotency via unique event IDs.
- Optimistic concurrency control via sequence numbers.
- A natural foundation for later Kafka integration (the event store can be backed by Kafka in Stage‑2).

In Stage‑1, the event store is **in‑memory** (`InMemoryTapEventStore`). There is no active event bus or message distribution within the monolith – the read side (spending report) queries the store directly. This keeps the MVP extremely simple.

## Decision

We select a **Modular Monolith** using **Hexagonal Architecture** as the uniform deployment unit for all three phases. The core is event‑sourced from day one, but the event backbone is **passive storage**, not an active message bus.

- **Stage‑1 implementation:**
  - Event store: in‑memory, implementing `TapEventPublishingPort` and `TapEventFetchingPort`.
  - No external broker (Kafka) – all communication is local method calls.
  - Read side: queries the event store directly (no event listeners).
  - Profile: `stage-1` (hyphenated).

- **Stage‑2 implementation:**
  - Replace the in‑memory event store with a persistent PostgreSQL store (and Kafka as the distribution backbone).
  - The core’s port interfaces remain unchanged; only the adapter is swapped.
  - Add MQTT‑to‑Kafka bridge for hardware telemetry.
  - Profile: `stage-2`.

- **Stage‑3 implementation:**
  - Add Spring AI adapters for LLM inference.
  - Route AI commands via the same Kafka topics.
  - Isolate inference in a separate thread pool or sidecar.
  - Profile: `stage-3`.

The system always compiles and runs as a single Spring Boot JAR. Infrastructure (Kafka, PostgreSQL) is enabled dynamically via profiles. Microservice extraction is deferred and governed by `microservice-extraction-rules.md`.

## Consequences

### Positive
- **Single executable**: Simple CI/CD and deployment.
- **Core invariance**: Replacing the event store with a Kafka‑backed implementation requires no core changes.
- **Unified event shape**: UI, hardware, and future AI inputs all become identical `TapEvent` records.
- **No premature messaging complexity**: Stage‑1 uses no active message bus, keeping the MVP fast to develop and test.

### Negative
- **Package discipline required**: ArchUnit tests enforce core/adapter isolation.
- **Stage‑2 infrastructure footprint**: Developers must run Kafka and PostgreSQL containers locally.
- **Stage‑3 concurrency**: Heavy AI tasks need careful thread pool configuration to avoid starving web requests.

## Compliance with Project Phases (Updated)

| Stage | Event Storage Engine          | Hardware Integration               | Architecture Style                  |
|-------|-------------------------------|------------------------------------|-------------------------------------|
| 1     | In‑memory append‑only store   | Simulated via Angular UI (REST)    | Modular monolith, in‑memory event store, no active messaging |
| 2     | PostgreSQL event store + Kafka| Physical taps via MQTT‑to‑Kafka    | Same monolith, swapped persistence adapter, Kafka for distribution |
| 3     | Same as Stage‑2               | Same as Stage‑2 + AI command topics| Same monolith, added Spring AI adapters, isolated inference |
