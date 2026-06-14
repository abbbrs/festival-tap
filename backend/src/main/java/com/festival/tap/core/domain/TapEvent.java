package com.festival.tap.core.domain;

import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapEventPublishingPort;

import java.time.Instant;
import java.util.UUID;

/**
 * <h1>Immutable Domain Event – Tap Operational State Transition</h1>
 *
 * <p>This record represents an unchangeable, point‑in‑time fact capturing a
 * concrete state transition of a physical tap asset (e.g., opening or closing
 * the fluid flow). It serves as the fundamental building block of the
 * event‑sourced core: every change to a tap’s operational lifecycle is
 * recorded as an instance of this event.</p>
 *
 * <p>Once created and appended to the event store, a {@code TapEvent} is never
 * modified or deleted. The current status of a tap is derived by replaying
 * all events for that tap in sequence order. This design ensures a complete,
 * auditable, and replayable history.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Domain Entity / Value Object</b> – This record is part of the core
 * domain model, independent of any framework or infrastructure. It is used by
 * the application services that implement inbound ports (e.g.,
 * {@code TapEventIngressUseCase}) and is passed to outbound ports
 * ({@link TapEventPublishingPort} for persistence,
 * {@link TapEventFetchingPort} for retrieval).</p>
 *
 * <h3>Immutable by Design</h3>
 * <p>All fields are final; there are no setters. The record’s compact
 * constructor does not perform any business validation (that belongs to the
 * command layer), but it may enforce structural integrity (e.g., non‑null
 * checks). The event is fully self‑contained and carries all necessary
 * metadata to be processed independently.</p>
 *
 * <hr>
 * <h2>Architectural Guardrails – Dual Identity Separation</h2>
 * <p>To guarantee resilience across the three evolutionary stages
 * (in‑memory simulation, distributed Kafka, cloud‑scale event sourcing),
 * this event type maintains a strict separation between <b>System‑Space</b>
 * identifiers and <b>Domain‑Space</b> identifiers. This prevents design drift
 * and allows each identity to evolve independently.</p>
 *
 * <ul>
 *   <li>
 *     <b>{@link #eventId()} – System Space</b><br>
 *     A globally unique identifier (UUID) that tracks this specific instance
 *     of telemetry notification. It is completely decoupled from business
 *     logic and exists exclusively to solve distributed systems engineering
 *     problems:
 *     <ul>
 *       <li><i>Strict Idempotency:</i> Under at‑least‑once delivery semantics
 *           (introduced in Stage‑2 and Stage‑3), the event store uses this ID
 *           to reject duplicate events, ensuring that the same fact is never
 *           applied twice.</li>
 *       <li><i>Distributed Observability:</i> The event ID serves as a
 *           deterministic tracing token, correlated across application logs,
 *           metrics dashboards, and side‑effect audit streams.</li>
 *       <li><i>Kafka Idempotency Guard:</i> The
 *           {@code KafkaIdempotencyGuard} component uses this ID to filter
 *           duplicates before they reach the database.</li>
 *     </ul>
 *   </li>
 *   <li>
 *     <b>{@link #tapId()} – Domain Space</b><br>
 *     The functional business identifier of the underlying Tap Aggregate Root.
 *     Modeled as a {@code String} (not a dedicated type) to align with
 *     driving and driven ports (e.g., {@code TapEventFetchingPort.historyOf(tapId)})
 *     and to directly accept flexible hardware edge tokens (MAC addresses,
 *     serial numbers, QR‑code values) without conversion overhead. This
 *     string also serves as the Kafka partitioning key, ensuring that all
 *     events for a single tap are processed in order.</li>
 *   <li>
 *     <b>{@link #sequenceNumber()} – Stream Order</b><br>
 *     A strictly increasing, gap‑less sequence number within the event stream
 *     of a single tap. The first event for a tap has sequence number
 *     {@code 1}, the second {@code 2}, etc. This number is used for
 *     optimistic concurrency control: the event store will only accept an
 *     event if its {@code sequenceNumber} equals the current stream length
 *     {@code + 1} (or if the caller provides the expected next number via
 *     {@code TapEventPublishingPort.append(event, expectedSequenceNumber)}).
 *     Sequence numbers are managed by the event store and are part of the
 *     domain fact so that replay can reconstruct order without relying on
 *     database internal identifiers.</li>
 *   <li>
 *     <b>{@link #status()} – Operational State</b><br>
 *     A plain string representing the discrete state captured at the moment
 *     of transition. In the current MVP the allowed values are {@code "OPEN"}
 *     and {@code "CLOSED"}. Because the API contract uses plain strings,
 *     the domain does not constrain this field with an enum – validation is
 *     performed by the command object ({@code TapEventCommand}) before an
 *     event is ever created. This decoupling allows future status values
 *     (e.g., {@code "PAUSED"}, {@code "ERROR"}) to be added without changing
 *     the event schema or the domain layer.</li>
 *   <li>
 *     <b>{@link #occurredAt()} – Temporal Anchor</b><br>
 *     A server‑side UTC timestamp (RFC 3339) that marks the exact instant
 *     when the event was committed to the event store. This field is set by
 *     the infrastructure adapter (e.g., the controller or Kafka consumer) and
 *     must never be provided by an external client. It is used for ordering
 *     events in rare cases where sequence numbers are unavailable (e.g.,
 *     initial import of legacy data) and for audit logging. For normal
 *     operations, the sequence number is the primary order determinant.</li>
 * </ul>
 *
 * <hr>
 * <h2>Construction and Validation</h2>
 * <p>Instances of {@code TapEvent} are typically created by an application
 * service after a command has passed business rule validation. The compact
 * constructor enforces basic structural integrity:</p>
 * <ul>
 *   <li>{@code sequenceNumber} must be {@code >= 1}.</li>
 *   <li>{@code eventId} and {@code tapId} must not be {@code null}.</li>
 *   <li>{@code status} must not be {@code null} or blank.</li>
 *   <li>{@code occurredAt} must not be {@code null}.</li>
 * </ul>
 * <p>Business‑rule validation (e.g., “cannot open an already open tap”) is
 * performed by the calling service using the event stream fetched via
 * {@link TapEventFetchingPort}. This event record itself does not enforce
 * business invariants.</p>
 *
 * <hr>
 * <h2>Evolution Across Deployment Stages</h2>
 * <ul>
 *   <li><b>Stage‑1 (In‑Memory):</b> Events are stored in thread‑safe
 *       collections; sequence numbers are managed by {@code AtomicLong}.
 *       The event record remains unchanged.</li>
 *   <li><b>Stage‑2 (PostgreSQL + Kafka):</b> The same event record is
 *       serialised to JSON and stored in a database table. It is also
 *       published as a Kafka message using a schema that mirrors these fields.
 *       The sequence number is part of the database primary key
 *       {@code (tap_id, sequence_number)} to enforce order.</li>
 *   <li><b>Stage‑3 (Cloud Event Sourcing):</b> The event may be the primary
 *       payload in a distributed log (e.g., Kafka). Sequence numbers may be
 *       managed by the producer with a coordination service (e.g., ZooKeeper
 *       or a lightweight database). The event structure stays identical,
 *       ensuring that all components built on earlier stages continue to
 *       function.</li>
 * </ul>
 *
 * <hr>
 * <h2>Business Risk if this Event is Misused or Malformed</h2>
 * <ul>
 *   <li><b>P0 – Lost order:</b> If {@code sequenceNumber} is not strictly
 *       increasing, the state rebuilding logic will produce incorrect results,
 *       leading to wrong billing and operational decisions.</li>
 *   <li><b>P0 – Duplicate event ID:</b> Without proper idempotency (via
 *       {@code eventId}), the same physical action could be applied multiple
 *       times, corrupting the event log and financial data.</li>
 *   <li><b>P1 – Wrong status string:</b> A typo or unexpected status value
 *       (e.g., "OPN") would break the command validator. That is why the core
 *       never interprets the status string directly; it is passed through and
 *       only compared in command validation logic.</li>
 *   <li><b>P2 – Missing timestamp:</b> If {@code occurredAt} is {@code null},
 *       audit trails and chronological recovery become impossible.</li>
 * </ul>
 *
 * @param sequenceNumber the position of this event within the tap’s event
 *                       stream (1‑based, strictly increasing)
 * @param eventId        the globally unique identifier for this specific
 *                       event instance (used for idempotency and tracing)
 * @param tapId          the business identifier of the tap asset (e.g.,
 *                       "TAP-BRU-01" or MAC address)
 * @param status         the operational state value (e.g., "OPEN" or "CLOSED")
 * @param occurredAt     the server‑side UTC timestamp when the event was
 *                       committed (never supplied by the client)
 *
 * @see TapEventPublishingPort
 * @see TapEventFetchingPort
 * @see com.festival.tap.core.port.in.command.TapEventCommand
 */
public record TapEvent(
        long sequenceNumber,
        UUID eventId,
        String tapId,
        String status,
        Instant occurredAt
) {

    /**
     * Compact constructor enforcing structural integrity.
     *
     * @throws IllegalArgumentException if any required field is {@code null}
     *         or invalid (e.g., {@code sequenceNumber} less than 1,
     *         {@code status} blank)
     */
    public TapEvent {
        if (sequenceNumber < 1) {
            throw new IllegalArgumentException("sequenceNumber must be >= 1");
        }
        if (eventId == null) {
            throw new IllegalArgumentException("eventId must not be null");
        }
        if (tapId == null || tapId.isBlank()) {
            throw new IllegalArgumentException("tapId must not be null or blank");
        }
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("status must not be null or blank");
        }
        if (occurredAt == null) {
            throw new IllegalArgumentException("occurredAt must not be null");
        }
    }

    /**
     * Returns a human‑readable summary of the event for logging purposes.
     *
     * @return a compact string representation including the tap ID, status,
     *         sequence number, and event ID (truncated for brevity)
     */
    @Override
    public String toString() {
        return String.format("TapEvent{tapId=%s, status=%s, seq=%d, eventId=%s}",
                tapId, status, sequenceNumber, eventId.toString().substring(0, 8));
    }
}