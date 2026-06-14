# ADR-0005: Frontend Architecture and Stage 1 Simulation UI Strategy

**Status:** Accepted (June 07, 2026)

## Context

During Stage 1, developers and stakeholders need a visual interface to simulate physical tap actions and display live metrics. This interface serves two roles: a **driving adapter** (sending OPEN/CLOSE commands via REST) and a **driven monitoring viewer** (showing tap states and usage). To stay consistent with the backend’s hexagonal architecture, the frontend must isolate UI components from transport mechanics, allowing future evolution to streaming (SSE/WebSockets) or distributed push without rewriting the view layer.

## Decision

We select **Angular** as the framework and structure the frontend around strict separation of concerns, following these principles:

- **Presentation layer** uses standalone Angular components that only render templates and capture user events. They have no direct knowledge of HTTP, URIs, or network protocols.
- **Domain/state model** consists of lightweight, immutable TypeScript interfaces that mirror the backend JSON schemas.
- **Infrastructure/services layer** encapsulates all backend communication (HTTP client, later WebSockets or SSE). Services manage reactive state (e.g., using Angular Signals) and expose read‑only data streams to components.
- **No business logic** resides in components; they delegate all actions to services and subscribe to state signals.

## Evolutionary Strategy

By hiding network details behind service boundaries, the frontend can evolve with the backend:

- **Stage 1:** Services use simple `HttpClient` calls to simulate hardware.
- **Stage 2:** Services can switch to Server‑Sent Events (SSE) or WebSockets without changing components.
- **Stage 3:** Real‑time telemetry views can be added by extending the service layer, leaving existing simulation controls intact.

## Consequences

### Positive

- Components remain framework‑agnostic regarding data transport; only services know about HTTP or streaming.
- Reactive state (Angular Signals) provides efficient, lock‑free UI updates without heavy external stores.
- Easy to mock services for testing or to simulate backend responses.

### Negative

- Developers must manage subscription lifecycles carefully, especially when moving to persistent streams (Stage 2+), to avoid memory leaks.
- Initial separation requires more boilerplate but pays off in maintainability.