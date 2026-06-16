# ADR-0012: Frontend Test Strategy – Trust Decomposition (Angular)

**Status:** Accepted (June 16, 2026)

## Context

The frontend is an Angular 19 standalone application that interacts with the backend via REST.
It has its own hexagonal‑like structure: smart components (containers), dumb components (presentational),
services (API, state, tracking), interceptors, guards, and a routing layer.
To ensure reliability without duplicating backend tests, we need a layered test strategy that gives fast feedback,
localises failures, and mechanically enforces architectural patterns.
Additionally, user stories that involve UI behaviour must be verified with executable acceptance scripts.

## Decision

We adopt **trust decomposition** for the frontend, mirroring the backend strategy.
Each layer is tested with the most appropriate tool, integration tests are minimal,
acceptance scripts (Playwright) live alongside user stories, and structural architecture tests
(ESLint + dependency‑cruiser + Angular compiler checks) enforce component boundaries and the Open‑Closed Principle.

### Test Layers


                          /    \
                         / E2E  \          Playwright (mocked API, no backend)
                        /--------\
                       /          \         ~ 2-5 tests per critical user journey
                      / Integration\      Angular TestBed + HttpClientTestingModule
                     / (limited)    \    (services + interceptors together)
                    /----------------\
                   /    Component     \   Jasmine + TestBed (shallow/mocked services)
                  /   (smart + dumb)   \  ~ 10-20 tests per feature
                 /----------------------\
                /      Unit tests        \  Jasmine (pure, isolated, fast)
               /  (services, guards,      \ ~ 50-100 tests for whole app
              /    pipes, interceptors)    \
             /------------------------------\

1. **Unit Tests (Services, Pipes, Guards, Interceptors)**
    - Pure Jasmine + Angular TestBed (isolated, no DOM)
    - Verify business logic, error handling, data transformation, routing logic.
    - Mock all dependencies (HttpClient, Router, other services).
    - Example: `OpenTapTrackerService`, `CloseAllTapsService`, `AuthGuard`, `TapTrackingInterceptor`.

2. **Component Tests (Dumb Components)**
    - Shallow rendering (TestBed) with minimal stubs.
    - Verify `@Input()` binding, `@Output()` events, DOM rendering (CSS classes, text content).
    - No service injection; all data passed via inputs.
    - Example: `ConfirmModalComponent`, `HeaderComponent`, `FooterComponent`.

3. **Component Tests (Smart Components)**
    - TestBed with mocked services (`jasmine.createSpyObj`).
    - Verify async behaviour (HTTP calls, navigation), state changes (open/close), conditional rendering.
    - Example: `TapListComponent` (mocked `ApiService` and `OpenTapTrackerService`).

4. **HTTP Interceptor Tests**
    - Use `HttpClientTestingModule` to simulate requests.
    - Verify that interceptors modify requests (headers, URL) or handle responses (error, success).
    - Example: `TapTrackingInterceptor` (adds/removes tap ID in tracker).

5. **Routing & Guard Tests**
    - Use `RouterTestingModule` with fake navigation.
    - Verify that `CanDeactivate` guards show modals and block navigation when conditions are met.
    - Example: `canDeactivateBar` guard.

6. **Integration Tests (Limited)**
    - Small set of `@ComponentIntegrationTest` (or full TestBed with real router and services mocked at module level).
    - Cover one happy path per feature and one critical error path to prove wiring.
    - No e2e duplication.

7. **Acceptance Scripts (Playwright E2E)**
    - Placed in `user-stories/acceptance-front/` (e.g., `run-frontend-tests.sh`).
    - Use static Angular build (`npm run build`) served with SPA fallback (`npx serve -s`).
    - Mock all backend API calls using `page.route()` – no real backend required.
    - Verify full user journeys: opening/closing taps, spending report, navigation confirmation.
    - Each user story (US‑03, US‑04, etc.) has a corresponding Playwright test.
    - Executed in CI; they are the ultimate specification of UI behaviour.

8. **Structural Architecture Tests**
    - ESLint with custom rules:
        - Forbid direct `HttpClient` usage in dumb components.
        - Enforce prefix naming (standalone components, services in `core/services`).
    - `dependency‑cruiser`: enforce import boundaries (e.g., no import from `core/services` in `shared/components`).
    - Angular strict template checks (`strictTemplates`, `strictInjectionParameters`) in `tsconfig.json`.

9. **Visual Regression (Future)**
    - Optional: Percy or Playwright snapshots for critical pages (bar, admin, landing).
    - Run only on demand or in CI for pull requests that change styles.

## Consequences for Existing Code

- No redundant UI tests that duplicate business logic already tested in services.
- Smart components mock services; dumb components are purely presentational.
- Each frontend‑related user story includes a Playwright acceptance script.
- Architecture tests run in CI; violations block merging.
- Baseline for component interfaces can be frozen using custom script (optional).

## Positive Consequences

- Fast unit tests (no real HTTP or DOM).
- Clear failure localisation (service vs component vs e2e).
- No backend dependency for frontend e2e tests (fully mocked).
- User stories are mechanically verifiable via Playwright.
- Architectural boundaries enforced automatically.

## Negative Consequences

- More test classes and boilerplate.
- Playwright tests require static build and SPA server setup.
- Mocks must be kept in sync with API contracts (but contracts are stable).
- Freezing component APIs requires discipline (can be done with custom tooling).

## Compliance with Project Phases

**Stage 1 (MVP):**
- Unit + component tests for all services, guards, interceptors, and smart/dumb components.
- Playwright e2e tests for bar page (open/close, auto-close, navigation confirmation).
- No backend needed for frontend e2e.

**Stage 2 (Payments, Kafka):**
- Add e2e tests for payment flow (mocked payment gateway).
- Add component tests for real‑time dashboards (WebSocket/SSE mocks).

**Stage 3 (AI):**
- Add e2e tests for AI assistant chat interface.
- Add unit tests for new AI‑related services.

## References

- Manifesto Principles 9, 13, 18.
- ADR-0011 (Backend Test Strategy)
- `development-planning-guide-frontend.txt`
- `playwright.config.ts`