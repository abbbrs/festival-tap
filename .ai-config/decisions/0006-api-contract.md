# ADR-0006: Contract‑First OpenAPI Design (Stage‑1 MVP)

**Status:** Accepted (June 07, 2026)

## Context

The Angular frontend and the Java backend must exchange data through a clear, versioned contract.

## Decision

We maintain a single OpenAPI 3.0 specification (`api-contract/swagger/swagger.yaml`) as the source of truth. DTOs are generated into the `infrastructure.rest.dto` package. All DTO names are prefixed with `Api` (e.g., `ApiDispenser`, `ApiStatusChangeRequest`). Optional fields are expressed by omission from the `required` array – we never use `nullable: true`. Status fields are plain strings (not enums) to keep the generator stable.

Controllers (in `adapter.web`) receive these generated DTOs, validate them, and then manually map them to core command objects (`CreateTapCommand`, `TapEventCommand`, `FetchUsageReportCommand`). The core never sees the generated DTOs.

### Main DTOs (from the actual specification)

- **`ApiCreateDispenserRequest`** – `{ flow_volume: number }`
- **`ApiDispenser`** – `{ id: string, flow_volume: number }`
- **`ApiStatusChangeRequest`** – `{ status: "open"|"close", updated_at: ISO8601 string }`
- **`ApiSpendingResponse`** – `{ amount: number, usages: ApiUsageLine[] }`
- **`ApiUsageLine`** – `{ opened_at: ISO8601, closed_at: ISO8601|null, flow_volume: number, total_spent: number }`
- **`ApiErrorResponse`** – `{ error: string, message: string, statusCode: number, timestamp: ISO8601 }`

## Consequences

- **Positive:** Clear separation of API contract from core logic; generated DTOs stay in infrastructure; no `JsonNullable` fragility; manual mapping makes the boundary explicit.
- **Negative:** Boilerplate mapping code in controllers; must keep the spec and code in sync manually (no automated round‑trip validation beyond the generator).