# ADR-0001: System Description, Business Context, and Additive Evolution Strategy

**Status:** Accepted (June 07, 2026)

## Context

### System Purpose and Additive Architecture Blueprint

This platform is engineered to manage, monitor, and commercialize a distributed network of automated beer tap dispensers deployed across temporary event environments like music festivals. The platform architecture executes along a three-stage evolutionary roadmap designed around a fluid, additive development paradigm.

**Stage 1, "La fête aux frais de la Princesse" (MVP):** Introduces free‑pouring focusing on core asset tracking, REST API interaction, and basic time‑based calculation frameworks. The MVP includes:

- Backend: Spring Boot 4, Java 21, hexagonal architecture, in‑memory event store implementing `TapEventPublishingPort` (append‑only, sequence numbers, optimistic locking, idempotency).
- Frontend: Angular 19 standalone application with a public bar view (tap list with real‑time volume tracking, progress bar, auto‑close at 0.15 L) and an admin dashboard for creating taps and viewing spending reports.
- Authentication: Basic authentication (hardcoded credentials `admin`/`admax`) protecting admin endpoints; public endpoints (status changes, tap listing) are unrestricted.
- API: OpenAPI 3.0 contract, generated DTOs in `infrastructure.rest.dto`.

**Stage 2, "L'addition s'il vous plaît":** Transforms the product into a commercial deployment by introducing contactless payments, an asynchronous Kafka‑driven event backbone, real‑time administrative dashboards, and physical hardware telemetry streams captured over MQTT. The Stage 1 in‑memory event store (`InMemoryTapEventStore` implementing `TapEventPublishingPort`) will be replaced with a persistent PostgreSQL store (with Kafka as the event distribution backbone) in Stage 2, while the core remains unchanged because it depends only on the port interface.

**Stage 3, "L'intelligence au fût":** Integrates a local LLM optimization layer using Spring AI to enable smart dispenser modes, multi‑language processing, and interactive administrative operational assistance.

To protect capital investment and engineering velocity, all system specifications are structured additively: each progressive milestone inherits the uncompromised codebase of the previous phase, appending new features cleanly while minimizing modifications to existing production components.

## Decision

We adopt this foundational system blueprint, formalizing the operational actors and modeled processes in an additive format to guide all subsequent architectural design records.

### Actors and Interactions Across Stages

The business model is driven by two primary operational actors whose interaction workflows scale incrementally through each phase of deployment.

**Stage 1:**
- **Festival Attendees (Consumers):** Interact with individual tap dispensers to draw free beverages, initiating and terminating fluid flow entirely via an Angular frontend (public bar view). The frontend enforces a soft volume limit of 0.15 L and automatically closes the tap when reached; the backend does not enforce this limit to keep the event log pure.
- **Administrators (Managers):** Interact using an Angular admin dashboard (protected by Basic Auth) to create new dispensers, track basic timeline telemetry, and view spending reports (total amount and per‑usage details).

**Stage 2:**
- **Festival Attendees (Consumers):** The interaction model shifts seamlessly from the web UI to direct interaction with physical hardware faucets triggered by integrated contactless payment terminals.
- **Administrators (Managers):** Maintain all baseline functionality from Stage 1 while gaining advanced capabilities to monitor real‑time dashboards and analyze detailed financial spending breakdowns across the festival grounds.

**Stage 3:**
- **Festival Attendees (Consumers):** Gain access to interactive, smart dispenser pouring modes driven by underlying automated routines.
- **Administrators (Managers):** Leverage local artificial intelligence tools to interact with the platform using natural language commands, receiving real‑time operational troubleshooting alerts and automated diagnostic assistance.

### Processes Modeled Across Stages

The core software domain translates real‑world physical fluid dynamics and event actions into a reliable digital ledger by mapping three foundational business processes.

**Asset Provisioning:**
- **Stage 1:** Handles explicit registration of a dispenser's digital identity (UUID) and stores its fixed physical flow rate capabilities. (Stage 2 will add hardware‑specific identifiers, such as MAC addresses or serial numbers, as secondary fields.)
- **Stage 2:** Appends physical hardware mapping fields, binding the software asset records to specific MQTT broker topics and contactless terminal IDs.
- **Stage 3:** Enhances this process by introducing automated asset tagging models that optimize tap placement based on historical festival layout data.

**The Fluid Flow Lifecycle:**
- **Stage 1:** Models the synchronous state transitions of an active tap asset. Driven explicitly by chronological open and close event markers supplied directly within client REST message payloads. The server does not generate timestamps for these state changes; it honors and ledger‑records the real‑world timeline asserted by the external source. All state changes are stored as immutable events with sequence numbers in an append‑only in‑memory event store (`InMemoryTapEventStore`) that implements the `TapEventPublishingPort` outbound interface. This provides auditability, idempotency, and optimistic concurrency control.
- **Stage 2:** Extends this exact process to ingest asynchronous telemetry streams from physical hardware valves, mapping raw flow‑meter pulse events directly into the existing chronological log framework without breaking baseline state validation rules. The event store implementation is replaced with a persistent PostgreSQL store (and Kafka for distribution), but the core depends only on the port interface, so no core changes are required.
- **Stage 3:** Introduces real‑time anomaly evaluation alongside this lifecycle, utilizing background processes to detect micro‑deviations in pouring sequences.

**Consumption Accounting:**
- **Stage 1:** Converts the raw time elapsed between an open and close marker into definitive volumetric units, aggregating these durations to construct basic consumption history profiles and spending reports per dispenser asset.
- **Stage 2:** Updates this calculation engine by integrating direct volumetric readings from hardware flow meters, evaluating the data alongside monetary rate structures to process real‑time contactless payment captures and flag transaction discrepancies.
- **Stage 3:** Appends predictive historical analysis to this accounting stream, allowing the system to forecast keg depletion schedules and evaluate automated consumption reports.

## Consequences

### Positive Consequences

- Establishing this comprehensive system definition ensures that the foundational architecture remains fully aligned with the long‑term project vision from day one.
- Breaking down actors and processes using a structured, additive format guarantees that early MVP implementations do not introduce technical debt or short‑sighted design patterns that would require destructive rewrites during subsequent development phases.
- The explicit documentation of the event‑sourced core (via `TapEventPublishingPort`), frontend volume limit, and Basic Authentication provides a clear baseline for Stage 2 and Stage 3 migrations.

### Negative Consequences

- Designing an additive system across three distinct commercial horizons demands significant upfront analysis and disciplined abstraction boundaries during the initial development phases.
- Developers must dedicate extra effort to maintain clean boundaries within the core application code to ensure that Stage 1 mechanisms remain unpolluted by placeholders for upcoming hardware or artificial intelligence modules.
- The MVP’s hardcoded Basic Authentication and client‑side volume limit are intentional simplifications; they will need to be replaced or extended in later stages (e.g., OAuth2, server‑enforced pour limits for paid pours).