# ADR-0002: Core Domain Logic – Business Rules and Processes

**Status:** Accepted (June 07, 2026)

## Context

The business needs to track every time a festival attendee opens or closes a beer tap, and later calculate how much beer was poured and what it costs. The system must keep a reliable, auditable history of all actions. To achieve this, we model the core business domain around immutable records of events (open/close) and derive consumption reports from those records.

## Decision

We define three core business concepts: **Dispenser** (the physical tap with its flow rate), **DispenserEvent** (a recorded action of opening or closing), and **UsageSession** (a complete pouring period from open to close). Business rules are enforced when events are recorded and when reports are generated.

### Business Entities (What Is Stored)

**Dispenser** (called `Tap` in implementation)
- Has a unique identifier (e.g., a serial number or UUID).
- Has a fixed flow volume (litres per second) – a physical property of the tap.
- The price per litre is **not** attached to the dispenser; it is a global business rule (€12.25 for the MVP). This allows the festival to change prices without reconfiguring every tap.

**DispenserEvent** (called `TapEvent` in implementation)
- Records a single action: opening or closing.
- Contains:
  - A sequence number (so events for one dispenser are ordered).
  - A unique event ID (to avoid counting the same action twice).
  - The dispenser it belongs to.
  - The action type: `open` or `close`.
  - The time when the action happened (provided by the client – e.g., the attendee’s device).

Once recorded, an event never changes. New events are always added at the end.

### Derived Business Information (Calculated When Needed)

**UsageSession** (called `PourSession` in implementation)
- Represents a single pouring incident: from an `open` to the next `close`.
- Contains: opening time, closing time (if already closed), the tap’s flow volume, and the price per litre at the time of pouring.
- Can compute:
  - How long the tap was open (duration).
  - How many litres were poured (duration × flow volume).
  - How much it costs (litres × price per litre).

**AnalyticsSummary** (called `TapUsageReport` in implementation)
- For a given dispenser, lists all its usage sessions.
- Includes a snapshot time – the moment the report is generated.
- Calculates the total amount spent (sum of costs of all sessions).
- Indicates whether the tap is currently open (i.e., the last event was an `open` without a following `close`).

**Current Status** (not stored)
- Determined by looking at the last recorded event: if it’s `open`, the tap is open; if `close`, it’s closed. Used for UI display.

### Business Processes and Rules

**Process 1: Recording an action (opening or closing)**
1. Look at all past events for that dispenser, in order.
2. Determine the current status: start with `closed`, then apply each event; the last event’s action is the current status.
3. Apply the business rule:
  - If the action is `open` and the current status is `open` → reject (cannot open an already open tap).
  - If the action is `close` and the current status is `close` → reject (cannot close an already closed tap).
4. If the rule passes, record the new event with the next sequence number.

**Process 2: Generating a spending report**
1. Retrieve all events for the dispenser, in order.
2. Walk through the events to build usage sessions:
  - When you see an `open`, start a new session and record the opening time.
  - When you see a `close`, complete that session with the closing time.
  - If you see an `open` while a session is already open → the event sequence is invalid (e.g., two opens in a row) → report cannot be generated.
  - If you see a `close` without an open session → also invalid → report cannot be generated.
3. If the sequence ends with an `open` (no closing event yet), keep that session as “still open”.
4. For each closed session:
  - Duration = closing time – opening time (in seconds).
  - Volume = duration × flow volume of the tap.
  - Cost = volume × price per litre (global business rule).
5. For an open session: use the report’s snapshot time (the moment the report is requested) instead of a closing time.
6. Sum the costs of all sessions to get the total amount spent.

**Idempotency business rule**  
If the same event ID is submitted twice (e.g., the attendee’s device retried the request), the second submission is ignored. This ensures that a single physical action is not counted twice.

**Data integrity rule**  
If the event sequence ever violates the alternating open/close pattern, the system rejects report generation and signals that the history is corrupted. An operator must investigate and repair the sequence manually.

## Consequences

### Benefits for the Business

- **Complete audit trail**: Every open and close is recorded forever. No information is lost.
- **Predictable reports**: Running the report on the same history always gives the same result.
- **Clear business rules**: The rules are explicit and centralised, not hidden in code scattered around.
- **Flexibility**: The price per litre is a global setting, not attached to each tap, so changing prices is easy.

### Limitations and Risks

- **Rounding**: Volume and cost are calculated using decimal numbers; very small fractions may not be perfectly precise. For a free‑pour MVP this is acceptable. For a paid system, we would need exact decimal arithmetic.
- **History corruption**: If the event sequence becomes invalid (e.g., two opens in a row), reports stop working until the sequence is fixed. This is rare but possible.
- **Manual repair**: There is no automated way to fix a corrupted sequence; an operator must examine the events and correct them.