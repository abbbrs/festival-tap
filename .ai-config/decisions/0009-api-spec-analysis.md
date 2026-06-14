# REST API DESIGN & ARCHITECTURAL COMPLIANCE REPORT

**Project:** Fullstack Technical Challenge - Beer Tap Dispenser API  
**Date:** June 06, 2026  
**Author:** API Design Architecture Team  
**Status:** Final Architectural Design Proposal

---

## 1. TECHNICAL REQUIREMENTS & ENVIRONMENT OVERVIEW

The system establishes a backend control layer responsible for driving electronic, IoT-enabled beer tap dispensers. The primary application logic must cleanly map physical machine actions to deterministic database state mutations.

The core operational actions required by the technical specification are:
*   Creating and provisioning new dispenser hardware assets in the database.
*   Managing live operational tap states (opening or closing flow mechanisms).
*   Tracking real-time fluid usage data to calculate total volume throughput.
*   Computing real-time financial tracking metrics and aggregate cost parameters.

**Specification & Sandbox Infrastructure:**
*   **OpenAPI Specification Documentation:** [Stoplight Docs](https://rviewer.stoplight.io/docs/beer-tap-dispenser/juus8uwnzzal5-beer-tap-dispenser)
*   **Upstream Evaluation Mock Server Base URL:** `https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725`


## 2. QUERYING RESULTS

To analyze the current design of the contract and evaluate how it functions under both standard and exceptional edge cases, we executed a diagnostic suite against the upstream mock server. These isolated terminal verification runs capture the exact wire behavior, headers, and payload structures returned by the current mock.

### CODESET A: `POST /dispenser`

The contract specifies that this route initializes a new dispenser asset. The promissed responses defined by the specification layout are limited to:
*   `200`: Dispenser created correctly
*   `500`: Unexpected API error

#### Verification Run (Success Path)
```bash
alba@Aleksei-MacBook-Air festival-tap % curl -s -i -X POST \
https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725/dispenser \
-H "Content-Type: application/json" \
-H "Prefer: example=default" \
-d '{"flow_volume": 0.064}'
HTTP/2 200
date: Sat, 06 Jun 2026 11:39:11 GMT
content-type: application/json
set-cookie: GCLB=CPumnMO1_s3dRBAD; path=/; HttpOnly
set-cookie: _cfuvid=LyAEumLgfs6gN3Tg7R2ozJK_uRE3mw4_NxOQL7.ytrI-1780745951.1857426-1.0.1.1-7J21yrquIZxCuJl3CwvpkmqKWCM23q7asCWQc1lSP7k; HttpOnly; SameSite=None; Secure; Path=/; Domain=stoplight.io
cf-ray: a0772292eda028ef-MAD
cf-cache-status: DYNAMIC
server: cloudflare
vary: accept-encoding
via: 1.1 google
access-control-allow-headers: *
access-control-allow-methods: GET,POST,PUT,PATCH,DELETE,HEAD,OPTIONS,TRACE
alt-svc: h3=":443"; ma=86400

{"id":"e678cd48-76cc-474c-b611-94dd2df533cb","flow_volume":0.0653}%
```

#### Verification Run (Error Path via Mock Header Rule)
```bash
alba@Aleksei-MacBook-Air festival-tap % curl -s -i -X POST \
https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725/dispenser \
-H "Content-Type: application/json" \
-H "Prefer: code=500" \
-d '{"flow_volume": 0.064}'
HTTP/2 500
date: Sat, 06 Jun 2026 12:15:04 GMT
content-length: 0
set-cookie: GCLB=CJqZrOLLkoqLWxAD; path=/; HttpOnly
set-cookie: _cfuvid=BDein9_OPYnk_PlPlkqeT.LzYKSrrbw0gu.3JOqt.Tg-1780748104.6013923-1.0.1.1-xZChvYnOYh2jeIgfIZiTiiug7zhdeeic0tnTNRpz3h0; HttpOnly; SameSite=None; Secure; Path=/; Domain=stoplight.io
cf-ray: a0775725cd4804ad-MAD
cf-cache-status: DYNAMIC
server: cloudflare
via: 1.1 google
access-control-allow-headers: *
access-control-allow-methods: GET,POST,PUT,PATCH,DELETE,HEAD,OPTIONS,TRACE
alt-svc: h3=":443"; ma=86400
vary: accept-encoding
```
### CODESET B: `PUT /dispenser/{id}/status`

The contract specifies that this route alters the active flow mechanic of the valve. The promisssed responses defined by the specification layout are:
*   `202`: Status of the tap changed correctly
*   `409`: Dispenser is already opened/closed
*   `500`: Unexpected API error

#### Verification Run (Success Path)
```bash
alba@Aleksei-MacBook-Air festival-tap % curl -s -i -X PUT \
https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725/dispenser/e678cd48-76cc-474c-b611-94dd2df533cb/status \
-H "Content-Type: application/json" \
-H "Prefer: example=default" \
-d '{"status": "open", "updated_at": "2022-01-01T02:00:00Z"}' \
-w "\nHTTP %{http_code}\n"
HTTP/2 202
date: Sat, 06 Jun 2026 12:26:49 GMT
content-length: 0
set-cookie: GCLB=CPfoz_uZ78--kwEQAw; path=/; HttpOnly
set-cookie: _cfuvid=5tTB.B.Dokz.t4wbJSHCfI78cabw8UNpUzc7s5mErM0-1780748809.7536502-1.0.1.1-8ejRUsC6LoXP3pV20aRqZHb5LQQM3FQTu9zGz1kElPw; HttpOnly; SameSite=None; Secure; Path=/; Domain=stoplight.io
cf-ray: a077685cf95acbc3-MAD
cf-cache-status: DYNAMIC
server: cloudflare
via: 1.1 google
access-control-allow-headers: *
access-control-allow-methods: GET,POST,PUT,PATCH,DELETE,HEAD,OPTIONS,TRACE
alt-svc: h3=":443"; ma=86400
vary: accept-encoding

HTTP 202
```

#### Verification Run (Conflict State Path)
```bash
alba@Aleksei-MacBook-Air festival-tap % curl -s -i -X PUT \
https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725/dispenser/e678cd48-76cc-474c-b611-94dd2df533cb/status \
-H "Content-Type: application/json" \
-H "Prefer: code=409" \
-d '{"status": "open", "updated_at": "2022-01-01T02:00:00Z"}' \
-w "\nHTTP %{http_code}\n"
HTTP/2 409
date: Sat, 06 Jun 2026 12:30:39 GMT
content-length: 0
set-cookie: GCLB=CO7S9LS-naub_QEQAw; path=/; HttpOnly
set-cookie: _cfuvid=zmi5RlCz7EGyH3NT7jx74.k0l0GsMvSNC3q0ZsUHRO8-1780749039.1036968-1.0.1.1-YjctjcZrz5zuwYenM4jiiFrC8fJplpSqynsoo9FdkBU; HttpOnly; SameSite=None; Secure; Path=/; Domain=stoplight.io
cf-ray: a0776df66d0fd943-MAD
cf-cache-status: DYNAMIC
server: cloudflare
via: 1.1 google
access-control-allow-headers: *
access-control-allow-methods: GET,POST,PUT,PATCH,DELETE,HEAD,OPTIONS,TRACE
alt-svc: h3=":443"; ma=86400
vary: accept-encoding

HTTP 409
```

#### Verification Run (Server Error Path)
```bash
alba@Aleksei-MacBook-Air festival-tap % curl -s -i -X PUT \
https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725/dispenser/e678cd48-76cc-474c-b611-94dd2df533cb/status \
-H "Content-Type: application/json" \
-H "Prefer: code=500" \
-d '{"status": "open", "updated_at": "2022-01-01T02:00:00Z"}' \
-w "\nHTTP %{http_code}\n"
HTTP/2 500
date: Sat, 06 Jun 2026 12:31:31 GMT
content-length: 0
set-cookie: GCLB=CJezi-a9_oSaTxAD; path=/; HttpOnly
set-cookie: _cfuvid=Fw6YwttZL0.1jgWrxhbSmM6W.2HnkI.SEXGJA1NlHnw-1780749091.5937035-1.0.1.1-eScBfuXSD.K8yIPCCO3fQTfcHhxRDWSpA3s8uRKXFFI; HttpOnly; SameSite=None; Secure; Path=/; Domain=stoplight.io
cf-ray: a0776f3e7f88d929-MAD
cf-cache-status: DYNAMIC
server: cloudflare
via: 1.1 google
access-control-allow-headers: *
access-control-allow-methods: GET,POST,PUT,PATCH,DELETE,HEAD,OPTIONS,TRACE
alt-svc: h3=":443"; ma=86400
vary: accept-encoding

HTTP 500
```
### CODESET C: `GET /dispenser/{id}/spending`

The contract specifies that this route fetches accumulated usage costs. The promisssed responses defined by the specification layout are:
*   `200`: Total amount spent by the dispenser
*   `404`: Requested dispenser does not exist
*   `500`: Unexpected API error

#### Verification Run (Success Path)
```bash
alba@Aleksei-MacBook-Air festival-tap % curl -s -i -X GET \
https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725/dispenser/e678cd48-76cc-474c-b611-94dd2df533cb/spending \
-H "Accept: application/json" \
-w "\nHTTP %{http_code}\n"
HTTP/2 200
date: Sat, 06 Jun 2026 14:13:18 GMT
content-type: application/json
set-cookie: GCLB=CI6C-fiS2Kq5KRAD; path=/; HttpOnly
set-cookie: _cfuvid=G_vMngrcorNFdC2hASL4Eq.rbv4GYsJ21v2H.rwVXyA-1780755198.366616-1.0.1.1-SYMBSaXtnSdmPZmrv89rgcM9rqRyN8AnKrxlDshdIlU; HttpOnly; SameSite=None; Secure; Path=/; Domain=stoplight.io
cf-ray: a0780455cab30144-MAD
cf-cache-status: DYNAMIC
server: cloudflare
vary: accept-encoding
via: 1.1 google
access-control-allow-headers: *
access-control-allow-methods: GET,POST,PUT,PATCH,DELETE,HEAD,OPTIONS,TRACE
alt-svc: h3=":443"; ma=86400

{"amount":57.678,"usages":[{"opened_at":"2022-01-01T02:00:00Z","closed_at":"2022-01-01T02:00:50Z","flow_volume":0.064,"total_spent":39.2},{"opened_at":"2022-01-01T02:50:58Z","closed_at":"2022-01-01T02:51:20Z","flow_volume":0.064,"total_spent":17.248},{"opened_at":"2022-01-01T13:50:58Z","closed_at":null,"flow_volume":0.064,"total_spent":1.23}]}
HTTP 200
```

#### Verification Run (Missing Resource Path)
```bash
alba@Aleksei-MacBook-Air festival-tap % curl -s -i -X GET \
https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725/dispenser/e678cd48-76cc-474c-b611-94dd2df533cb/spending \
-H "Accept: application/json" \
-H "Prefer: code=404" \
-w "\nHTTP %{http_code}\n"
HTTP/2 404
date: Sat, 06 Jun 2026 14:14:32 GMT
content-length: 0
set-cookie: GCLB=CMOH-oq6m_GS0AEQAw; path=/; HttpOnly
set-cookie: _cfuvid=flXBmrBk4znLFw4UXi_9xKvn16mbkYEewTckYAnTkr4-1780755272.1337752-1.0.1.1-qHN81pCE.BioT9ToGcuS9vjX_UqvydySSaBqiMoxGHk; HttpOnly; SameSite=None; Secure; Path=/; Domain=stoplight.io
cf-ray: a0780622da08b8c5-MAD
cf-cache-status: DYNAMIC
server: cloudflare
via: 1.1 google
access-control-allow-headers: *
access-control-allow-methods: GET,POST,PUT,PATCH,DELETE,HEAD,OPTIONS,TRACE
alt-svc: h3=":443"; ma=86400
vary: accept-encoding

HTTP 404
```

#### Verification Run (Server Error Path)
```bash
alba@Aleksei-MacBook-Air festival-tap % curl -s -i -X GET \
https://stoplight.io/mocks/rviewer/beer-tap-dispenser/90004725/dispenser/e678cd48-76cc-474c-b611-94dd2df533cb/spending \
-H "Accept: application/json" \
-H "Prefer: code=500" \
-w "\nHTTP %{http_code}\n"
HTTP/2 500
date: Sat, 06 Jun 2026 14:15:54 GMT
content-length: 0
set-cookie: GCLB=CJSDmMrMrMbDcBAD; path=/; HttpOnly
set-cookie: _cfuvid=chirBFsqyiHj8rc1ilJYjwM7NVZbE0khPMBvBfVmRVo-1780755354.254401-1.0.1.1-.3FTt.yWu90XdUeeOtngfMxh7KpYEXj34VPYG11Q6yA; HttpOnly; SameSite=None; Secure; Path=/; Domain=stoplight.io
cf-ray: a07808241c1dcfef-MAD
cf-cache-status: DYNAMIC
server: cloudflare
via: 1.1 google
access-control-allow-headers: *
access-control-allow-methods: GET,POST,PUT,PATCH,DELETE,HEAD,OPTIONS,TRACE
alt-svc: h3=":443"; ma=86400
vary: accept-encoding

HTTP 500
```
## 3. ANALYSIS AGAINST SPECIFICATION STANDARDS & BEST PRACTICES

### CODESET A: `POST /dispenser`

*   **Success (200 OK):** Violates RFC 9110 Section 15.3.2. A server handling an action that creates an entirely new record structure must respond with `201 Created`. Using a generic `200 OK` masks the precise lifecycle event and fails to establish the canonical path for the newly generated asset entity.
*   **Unexpected Error (500):** Returning a blank body leaves client integrations in a logical black hole. Without an application-level metadata payload, consumer layers cannot separate a transient gateway drop from a fatal codebase crash.

### CODESET B: `PUT /dispenser/{id}/status`

*   **Success (202 Accepted):** Violates RFC 9110 Section 15.3.3. Status code `202` explicitly signals asynchronous task scheduling (e.g., jobs pushed to an intermediate worker queue to be completed later). Because this status modification modifies live records synchronously, returning `202` is misleading. A clean `204 No Content` is mandatory.
*   **State Conflict (409 Conflict):** Violates RFC 9110 Section 15.5.10. A `409` error requires a clear description of the current state collision (such as trying to open a valve that is already open). Leaving it empty forces the client application to guess why the conflict happened.
*   **Unexpected Error (500):** Emitting `content-length: 0` makes system debugging impossible. It hides details from developers and forces client apps to process empty responses when errors occur.

### CODESET C: `GET /dispenser/{id}/spending`

*   **Success (200 OK):** Correctly aligned. The response returns an analytical representation matrix body containing calculated summaries along with nested collection arrays.
*   **Not Found (404 Not Found):** Violates RFC 9110 Section 15.5.5. Returning an empty body makes it impossible to tell whether the parent dispenser ID is completely missing from the system, or if the spending calculations sub-resource is simply empty.
*   **Unexpected Error (500):** Continues the incorrect practice of omitting diagnostic information, violating standard production system logging and tracking guidelines.
