# REST API DESIGN & ARCHITECTURAL COMPLIANCE REPORT

**Project:** Fullstack Technical Challenge - Beer Tap Dispenser API  
**Date:** June 06, 2026  
**Status:** Corrected API Specification (Compliant with RFC 9110)

---

## 1. CORRECTED ENDPOINT BEHAVIOR

The following defines the compliant API contract. All deviations from the original mock server are intentional and justified by REST standards.

### `POST /dispenser`

**Purpose:** Create a new dispenser asset.

#### Request body
```json
{
  "flow_volume": 0.064
}
```

#### Responses
*   **`201 Created`**
    *   **Headers:** `Location: /dispenser/{id}`
    *   **Body:**
        ```json
        {
          "id": "e678cd48-76cc-474c-b611-94dd2df533cb",
          "flow_volume": 0.064
        }
        ```
*   **`400 Bad Request`** (validation error)
    *   **Body:** `ApiErrorResponse` (see common schema)
*   **`500 Internal Server Error`**
    *   **Body:** `ApiErrorResponse`

---

### `PUT /dispenser/{id}/status`

**Purpose:** Open or close a tap (synchronous state change).

#### Request body
```json
{
  "status": "open", // or "close"
  "updated_at": "2022-01-01T02:00:00Z"
}
```
*(Note: updated_at is NOT accepted from client; server generates it.)*

#### Responses
*   **`204 No Content`**
    *   **Body:** *empty*
    *   **Reason:** State changed successfully; no representation returned.
*   **`400 Bad Request`** (invalid status value or missing body)
    *   **Body:** `ApiErrorResponse`
*   **`404 Not Found`** (dispenser does not exist)
    *   **Body:** `ApiErrorResponse`
*   **`409 Conflict`** (e.g., opening an already open tap)
    *   **Body:** `ApiErrorResponse` with message `"Dispenser already open"` or `"Dispenser already closed"`
*   **`500 Internal Server Error`**
    *   **Body:** `ApiErrorResponse`

---

### `GET /dispenser`

**Purpose:** List all dispensers.

#### Responses
*   **`200 OK`**
    *   **Body:** array of dispenser objects (same structure as `POST` response)
*   **`500 Internal Server Error`**
    *   **Body:** `ApiErrorResponse`

---

### `GET /dispenser/{id}/spending`

**Purpose:** Retrieve spending breakdown.

#### Responses
*   **`200 OK`**
    *   **Body:**
        ```json
        {
          "amount": 57.678,
          "usages": [
            {
              "opened_at": "2022-01-01T02:00:00Z",
              "closed_at": "2022-01-01T02:00:50Z",
              "flow_volume": 0.064, // The configured flow volume (litres/second) for the new dispenser
              "total_spent": 39.2
            },
            {
              "opened_at": "2022-01-01T13:50:58Z",
              "closed_at": null,
              "flow_volume": 0.064,
              "total_spent": 1.23
            }
          ]
        }
        ```
*   **`404 Not Found`**
    *   **Body:** `ApiErrorResponse` with error code `"DISPENSER_NOT_FOUND"`
*   **`500 Internal Server Error`**
    *   **Body:** `ApiErrorResponse`

---

### Common Error Response Schema (`ApiErrorResponse`)

```json
{
  "error": "DISPENSER_NOT_FOUND",                    // machine‑readable code
  "message": "Dispenser with ID ... does not exist.", // human‑readable
  "statusCode": 404,                                 // HTTP status code
  "timestamp": "2026-06-06T10:30:00Z"                // ISO 8601 UTC
}
```

All error responses (4xx, 5xx) **MUST** include this body with a meaningful message. Empty error responses are forbidden.

---

## 2. SUMMARY OF FIXES FROM ORIGINAL MOCK SERVER


| Endpoint | Original (Mock) | Fixed (Compliant) | Justification |
| :--- | :--- | :--- | :--- |
| **POST /dispenser** | 200 OK, no Location | 201 Created + Location | RFC 9110: resource creation |
| **POST /dispenser error** | empty 500 | 500 + ApiErrorResponse | Provide diagnostic info |
| **PUT /status success** | 202 Accepted, empty | 204 No Content | Synchronous operation, no body |
| **PUT /status conflict** | 409, empty | 409 + ApiErrorResponse | Explain conflict reason |
| **PUT /status error** | empty 500 | 500 + ApiErrorResponse | Provide diagnostic info |
| **GET /spending error** | empty 404/500 | 404/500 + ApiErrorResponse | Consistent error handling |
| **All error responses** | empty body | ApiErrorResponse body | Required for debuggability |

---

## 3. ARCHITECTURAL COMPLIANCE NOTES

*   **No client‑supplied timestamps:** The request for `PUT /status` omits `updated_at`. The server generates its own timestamps (`created_at`, `updated_at`) for all resources.
*   **Status field** is a plain string with description, not an enum (avoids fragile code generation).
*   **All schemas** are prefixed with "Api" (e.g., `ApiDispenser`, `ApiErrorResponse`).
*   **The API** uses `/api/v1` prefix in the local server URL to allow future versioning.
*   **All responses** include full resource representations where appropriate.

This corrected specification is the source of truth for the Beer Tap Dispenser MVP.


## 4. SWAGGER and OPEN API JSON SPEC

The Swagger UI is available at: http://localhost:8080/swagger-ui.html 
(Assuming the backend is running on port 8080)

login: admin
password: admax

The OpenAPI JSON specification can be found at: http://localhost:8080/v3/api-docs


## 5. cURL examples 

```
 curl -u admin:admax -X POST http://localhost:8080/api/v1/dispenser -H "Content-Type: application/json" -d '{"flow_volume": 0.064}'
{"id":"ad90dc3a-620b-4410-8dec-704ddc26f31c","flow_volume":0.064,"status":null,"created_at":null,"total_spent":null,"updated_at":null}%
```

```
curl -u admin:admax http://localhost:8080/api/v1/dispenser/ad90dc3a-620b-4410-8dec-704ddc26f31c/spending | jq .
```
