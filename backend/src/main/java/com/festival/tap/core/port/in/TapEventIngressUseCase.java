package com.festival.tap.core.port.in;

import com.festival.tap.core.domain.TapEvent;
import com.festival.tap.core.port.in.command.TapEventCommand;
import com.festival.tap.core.exception.SequenceConflictException;
import com.festival.tap.core.exception.TapNotFoundException;
import com.festival.tap.core.exception.TapAlreadyOpenException;
import com.festival.tap.core.exception.TapAlreadyClosedException;

/**
 * <h1>Tap Event Ingress Use Case (Inbound Port)</h1>
 *
 * <p>This use case is the primary entry point for processing operational commands
 * from physical or simulated taps. It receives a {@link TapEventCommand} containing
 * a desired state transition (e.g., {@code "open"} or {@code "close"}), validates
 * the transition against the current state derived from the event stream, and if valid,
 * appends a new immutable {@link TapEvent} to the event store.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Inbound (Driving) Port</b> – Exposes a use case to outer adapters
 * (REST controllers, Kafka consumers, MQTT gateways). These adapters convert
 * incoming telemetry frames into {@code TapEventCommand} objects and invoke
 * this method.</p>
 *
 * <h2>Behavioural Contract</h2>
 * <ol>
 *   <li><b>Retrieve tap configuration</b> – Using the outbound
 *       {@link com.festival.tap.core.port.out.TapRegistryPort}, verify that the
 *       tap exists. If not, throw {@link TapNotFoundException} (mapped to HTTP 404).</li>
 *   <li><b>Fetch current event stream</b> – Use
 *       {@link com.festival.tap.core.port.out.TapEventFetchingPort#streamForTap(String)}
 *       to obtain all past events for the tap, in ascending order.</li>
 *   <li><b>Derive current operational state</b> – Reduce the event stream to
 *       determine the current status. The reduction algorithm:
 *       <ul>
 *         <li>Start with status {@code "close"} (initial, because a newly created tap is closed).</li>
 *         <li>For each event, update status to the event’s {@code status} value.</li>
 *         <li>After processing all events, the resulting status is the current state.</li>
 *       </ul>
 *   </li>
 *   <li><b>Validate business rule</b> – Compare the command’s desired status with the current status:
 *       <ul>
 *         <li>If the command is {@code "open"} and current status is already {@code "open"},
 *             throw {@link TapAlreadyOpenException} (mapped to HTTP 409 Conflict).</li>
 *         <li>If the command is {@code "close"} and current status is already {@code "close"},
 *             throw {@link TapAlreadyClosedException} (mapped to HTTP 409 Conflict).</li>
 *       </ul>
 *   </li>
 *   <li><b>Generate next sequence number</b> – Obtain the current sequence number from the event store
 *       ({@link com.festival.tap.core.port.out.TapEventFetchingPort#getCurrentSequenceNumber(String)})
 *       and compute {@code nextSequence = current + 1}.</li>
 *   <li><b>Create domain event</b> – Build a new {@link TapEvent} with:
 *       <ul>
 *         <li>{@code sequenceNumber} = nextSequence</li>
 *         <li>{@code eventId} = {@link java.util.UUID#randomUUID()}</li>
 *         <li>{@code tapId} = from command</li>
 *         <li>{@code status} = command.normalizedStatus()</li>
 *         <li>{@code occurredAt} = server‑side {@link java.time.Instant#now()}</li>
 *       </ul>
 *   </li>
 *   <li><b>Append event</b> – Call
 *       {@link com.festival.tap.core.port.out.TapEventPublishingPort#append(TapEvent, long)}
 *       with the new event and {@code expectedSequenceNumber = nextSequence}.</li>
 *   <li><b>Handle concurrency conflicts</b> – If a {@link SequenceConflictException} occurs,
 *       it indicates another concurrent append. The implementation should re‑throw it
 *       (mapped to HTTP 409 with error code {@code SEQUENCE_CONFLICT}).</li>
 * </ol>
 *
 * <h2>Error Handling & HTTP Status Mapping</h2>
 * <ul>
 *   <li>{@link TapNotFoundException} → 404 Not Found (error code {@code TAP_NOT_FOUND})</li>
 *   <li>{@link TapAlreadyOpenException} → 409 Conflict (error code {@code TAP_ALREADY_OPEN})</li>
 *   <li>{@link TapAlreadyClosedException} → 409 Conflict (error code {@code TAP_ALREADY_CLOSED})</li>
 *   <li>{@link SequenceConflictException} → 409 Conflict (error code {@code SEQUENCE_CONFLICT})</li>
 *   <li>{@link com.festival.tap.core.exception.InvalidTapCommandException} → 400 Bad Request
 *       (thrown by the command constructor, not by the use case)</li>
 *   <li>Any other exception → 500 Internal Server Error</li>
 * </ul>
 *
 * <h2>Integration with Other Components</h2>
 * <ul>
 *   <li><b>Outbound ports used:</b>
 *     <ul>
 *       <li>{@link com.festival.tap.core.port.out.TapRegistryPort} – to check existence.</li>
 *       <li>{@link com.festival.tap.core.port.out.TapEventFetchingPort} – to read past events
 *           and current sequence number.</li>
 *       <li>{@link com.festival.tap.core.port.out.TapEventPublishingPort} – to append the new event.</li>
 *     </ul>
 *   </li>
 *   <li><b>Event publishing after append:</b> The event store implementation may also publish
 *       the event to a message bus (e.g., Spring events or Kafka) for asynchronous consumers.
 *       This is not the responsibility of the use case.</li>
 * </ul>
 *
 * <h2>Business Risk if this Use Case Fails</h2>
 * <ul>
 *   <li><b>P0 – Lost events:</b> If an exception occurs after creating the event but before
 *       appending, the state change is lost and the client receives an error. The client
 *       must retry.</li>
 *   <li><b>P0 – Invalid state transitions:</b> Without proper validation, a tap could be
 *       opened twice or closed twice, corrupting the event stream and financial reports.</li>
 *   <li><b>P0 – Concurrency corruption:</b> Without sequence checking, two concurrent
 *       opens could both succeed, creating two OPEN events without an intervening CLOSE.</li>
 *   <li><b>P1 – Missing tap check:</b> If a command is accepted for a non‑existent tap,
 *       it will be stored but later queries will fail to find the configuration, causing
 *       operational confusion.</li>
 * </ul>
 *
 * @see TapEventCommand
 * @see TapEvent
 * @see com.festival.tap.core.port.out.TapRegistryPort
 * @see com.festival.tap.core.port.out.TapEventFetchingPort
 * @see com.festival.tap.core.port.out.TapEventPublishingPort
 * @see SequenceConflictException
 * @see TapNotFoundException
 * @see TapAlreadyOpenException
 * @see TapAlreadyClosedException
 */
public interface TapEventIngressUseCase {

    /**
     * Processes a tap state change command, validates it against the current
     * operational state derived from the event stream, and appends a new immutable
     * event if the transition is allowed.
     *
     * <p>This method is the core orchestration for all tap operations (open/close).
     * It ensures that the event stream remains consistent, ordered, and free of
     * duplicate or invalid transitions.</p>
     *
     * <p><b>Idempotency note:</b> The method itself is not idempotent; it relies on
     * the event store to reject duplicate events based on {@code eventId}. The caller
     * should provide a unique {@code eventId} (e.g., UUID) to allow the store to
     * deduplicate.</p>
     *
     * @param command the validated ingress payload containing tap identifier,
     *                desired status, and metadata; never {@code null}
     * @throws TapNotFoundException if the tap ID does not exist in the registry
     * @throws TapAlreadyOpenException if the command is {@code "open"} and the tap is already open
     * @throws TapAlreadyClosedException if the command is {@code "close"} and the tap is already closed
     * @throws SequenceConflictException if an optimistic lock conflict occurs (concurrent append)
     */
    void registerTapState(TapEventCommand command);
}