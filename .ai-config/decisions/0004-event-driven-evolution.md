# ADR-0003: Event-Driven Evolution via Append-Only Event Store

**Status:** Accepted (June 07, 2026) – Updated for Stage-1 MVP.

## Context

The system must evolve from a single-node MVP (Stage-1) to a distributed IoT platform (Stage-2) and later add AI capabilities (Stage-3). The core business logic must remain unchanged across these stages. To achieve this, we need an event-driven architecture where all state changes are captured as immutable events, and the core communicates only through abstract ports.

## Decision

We adopt an event-sourced core using an append-only event store. The core exposes two outbound ports:

- `TapEventPublishingPort` – appends new events with optimistic concurrency.
- `TapEventFetchingPort` – retrieves all events of a tap in order.

No active event bus exists in Stage-1. The read side queries the store directly. Stage-2 will replace the in-memory store with a Kafka-backed persistent store, and Stage-3 will add AI consumers.

### 1. Core Event Model

The domain defines a single immutable event record containing:
- `sequenceNumber` – strictly increasing per tap (order)
- `eventId` – globally unique identifier (idempotency)
- `tapId` – business identifier of the tap
- `status` – either `"open"` or `"close"`
- `occurredAt` – client‑provided UTC timestamp

### 2. Invariant Core Service

`TapEventIngressService` implements the inbound port. It fetches existing events, derives current state, validates business rules (no open-on-open, no close-on-close), creates a new event with the next sequence number, and appends it via `TapEventPublishingPort`.

`TapUsageReportService` (read side) fetches events and reduces them into usage sessions (`PourSession`). No events are published; reports are on-demand.

### 3. Stage-1: In-Memory Event Store

- `InMemoryTapEventStore` implements both ports.
- Uses `ConcurrentHashMap`, `AtomicLong`, and a `Set` for idempotency.
- Optimistic concurrency: `append` checks expectedSequenceNumber.
- No external infrastructure. Profile: `stage-1`.

### 4. Stage-2: Kafka + Materialised View (Planned)

- Publish `TapEvent` to Kafka topic (keyed by `tapId`).
- Materialised view (e.g., PostgreSQL) for queries.
- `TapEventPublishingPort` writes to Kafka; `TapEventFetchingPort` reads from view.
- Core unchanged. Profile: `stage-2`.

### 5. Stage-3: AI Consumers (Planned)

- Additional consumers listen to the same Kafka topic.
- AI inference runs asynchronously, isolated from request threads.
- Core unchanged.

### 6. Concurrency and Resiliency

- **Write contention:** `SequenceConflictException` on mismatched expected sequence.
- **Duplicate events:** rejected via `eventId` set.
- **Network inversion (close before open):** detected as corruption on read side; no automatic reordering. Client must send events in correct order.

## Consequences

### Positive

- Core framework-free and storage-agnostic.
- Stage-2 requires only new adapters; core untouched.
- Full auditability and replayability.
- No database row locks.

### Negative

- Stage-1 in-memory storage does not survive restarts (acceptable for MVP).
- Network inversion leads to corruption exception (requires manual fix).
- No cross-service notifications in Stage-1 (added in Stage-2 via Kafka).

## Compliance with Project Phases

| Stage | Event Storage Engine | Concurrency Control | Active Distribution | Hardware Integration |
|-------|----------------------|---------------------|---------------------|-----------------------|
| 1 | In‑memory (`ConcurrentHashMap` + `AtomicLong`) | Sequence numbers with synchronized blocks | None (direct query) | Simulated via Angular UI (REST) |
| 2 | Kafka + materialised view (PostgreSQL) | Kafka partitioning + offsets | Kafka topics | Physical taps via MQTT‑to‑Kafka bridge |
| 3 | Same as Stage‑2 | Same as Stage‑2 | Same as Stage‑2 + AI consumer topics | Same as Stage‑2 + AI inference commands |