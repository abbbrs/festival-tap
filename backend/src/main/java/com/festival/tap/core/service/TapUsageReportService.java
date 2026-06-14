package com.festival.tap.core.service;

import com.festival.tap.core.domain.PourSession;
import com.festival.tap.core.domain.Tap;
import com.festival.tap.core.domain.TapEvent;
import com.festival.tap.core.domain.TapUsageReport;
import com.festival.tap.core.exception.CorruptedEventStreamException;
import com.festival.tap.core.exception.TapNotFoundException;
import com.festival.tap.core.port.in.TapUsageReportFetchingUseCase;
import com.festival.tap.core.port.in.command.FetchUsageReportCommand;
import com.festival.tap.core.port.out.PricingPort;
import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapRegistryPort;
import com.festival.tap.core.port.out.TimeProviderPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * <h1>Tap Usage Report Service – Application Layer (Read Side)</h1>
 *
 * <p>This service implements the {@link TapUsageReportFetchingUseCase} inbound port.
 * It reconstructs the operational timeline of a tap by replaying its immutable
 * event stream, builds individual pour sessions (both completed and ongoing),
 * and calculates aggregated usage and spending metrics. If the event stream is
 * malformed (e.g., duplicate OPEN events or a CLOSE without a matching OPEN),
 * the service throws a {@link CorruptedEventStreamException} instead of producing
 * incorrect data.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Application Service</b> – Orchestrates a read‑side query using outbound
 * ports: {@link TapRegistryPort} (to obtain tap configuration, specifically the
 * flow volume), {@link TapEventFetchingPort} (to retrieve the event stream),
 * {@link PricingPort} (to get the current price per litre), and
 * {@link TimeProviderPort} (to obtain the snapshot time for open sessions).</p>
 *
 * <h2>Behavioural Contract</h2>
 * <ol>
 *   <li>Validate the input command (non‑null, non‑blank tapId) – already enforced
 *       by the command record.</li>
 *   <li>Retrieve the tap configuration from the registry. If not found, throw
 *       {@link TapNotFoundException}.</li>
 *   <li>Fetch all events for the tap in ascending order via
 *       {@link TapEventFetchingPort#streamForTap(String)}.</li>
 *   <li>Process the event stream sequentially:
 *       <ul>
 *         <li>When an {@code OPEN} event is encountered:
 *           <ul>
 *             <li>If no session is currently open, start a new session and record
 *                 the opening timestamp.</li>
 *             <li>If a session is already open, the stream is corrupted – throw
 *                 {@link CorruptedEventStreamException} with a descriptive message
 *                 and log the error.</li>
 *           </ul>
 *         </li>
 *         <li>When a {@code CLOSE} event is encountered:
 *           <ul>
 *             <li>If a session is open, complete that session with the closing
 *                 timestamp, compute volume and cost, and add it to the list.</li>
 *             <li>If no session is open, the stream is corrupted – throw
 *                 {@link CorruptedEventStreamException}.</li>
 *           </ul>
 *         </li>
 *       </ul>
 *   </li>
 *   <li>After processing all events, if a session is still open (i.e., the event
 *       stream ends with an {@code OPEN}), include that session in the report
 *       with {@code closedAt = null}. This allows clients to see the currently
 *       active pour.</li>
 *   <li>Obtain the snapshot timestamp from {@link TimeProviderPort#now()} – this
 *       ensures that all calculations for open sessions use a consistent,
 *       report‑generation‑time instant.</li>
 *   <li>Return a {@link TapUsageReport} containing the list of all sessions
 *       (completed and open) and the total amount spent (sum of completed sessions
 *       plus the amount for the open session up to the snapshot).</li>
 * </ol>
 *
 * <h2>Error Handling & HTTP Status Mapping</h2>
 * <ul>
 *   <li>{@link TapNotFoundException} → 404 Not Found.</li>
 *   <li>{@link CorruptedEventStreamException} → 500 Internal Server Error
 *       (error code {@code CORRUPTED_EVENT_STREAM}).</li>
 *   <li>Any other exception (e.g., database connection failure) → 500.</li>
 * </ul>
 *
 * <h2>Business Risks if this Service Fails</h2>
 * <ul>
 *   <li><b>P0 – Incorrect revenue reporting:</b> If the reduction logic mis‑pairs
 *       OPEN/CLOSE events or ignores corruption, financial reports become
 *       unreliable, leading to wrong billing and potential revenue leakage.</li>
 *   <li><b>P0 – Silent data corruption:</b> If malformed event streams are
 *       silently fixed (e.g., by automatically closing a session on duplicate OPEN),
 *       the system would hide a critical data integrity issue, making it
 *       impossible to restore correct state later.</li>
 *   <li><b>P1 – Missing tap not detected:</b> Without explicit existence check,
 *       queries for non‑existent taps would return empty reports, confusing
 *       administrators.</li>
 *   <li><b>P2 – Open session omission:</b> If open sessions are excluded,
 *       clients cannot see currently active pours, degrading user experience.</li>
 *   <li><b>P0 – Non‑deterministic reports:</b> If the snapshot time is not captured
 *       consistently, the same report requested twice could show different values
 *       for an open session. Using {@link TimeProviderPort} ensures a single,
 *       fixed snapshot per report generation.</li>
 * </ul>
 *
 * @see TapUsageReportFetchingUseCase
 * @see FetchUsageReportCommand
 * @see TapRegistryPort
 * @see TapEventFetchingPort
 * @see PricingPort
 * @see TimeProviderPort
 * @see CorruptedEventStreamException
 */
public class TapUsageReportService implements TapUsageReportFetchingUseCase {

    private static final Logger log = LoggerFactory.getLogger(TapUsageReportService.class);

    private final TapRegistryPort tapRegistry;
    private final TapEventFetchingPort eventFetchingPort;
    private final PricingPort pricingPort;
    private final TimeProviderPort timeProvider;

    public TapUsageReportService(TapRegistryPort tapRegistry,
                                 TapEventFetchingPort eventFetchingPort,
                                 PricingPort pricingPort,
                                 TimeProviderPort timeProvider) {
        this.tapRegistry = tapRegistry;
        this.eventFetchingPort = eventFetchingPort;
        this.pricingPort = pricingPort;
        this.timeProvider = timeProvider;
    }

    /**
     * {@inheritDoc}
     *
     * <p>This implementation performs the full reconstruction of the tap's
     * timeline, validates the integrity of the event stream, and computes the
     * usage report. See the class‑level behavioural contract for details.</p>
     *
     * @param command the command containing the tap identifier (never {@code null})
     * @return a fully populated {@link TapUsageReport} with all sessions
     *         (completed and open) and total amount; never {@code null}
     * @throws TapNotFoundException if no tap configuration exists for the given ID
     * @throws CorruptedEventStreamException if the event stream is malformed
     */
    @Override
    public TapUsageReport fetchReportFor(FetchUsageReportCommand command) {
        String tapId = command.tapId();

        // 1. Retrieve tap configuration (needed for flow volume)
        Tap tap = tapRegistry.findById(tapId)
                .orElseThrow(() -> new TapNotFoundException(tapId));

        // 2. Fetch all events in ascending order
        List<TapEvent> events = eventFetchingPort.streamForTap(tapId);

        // 3. Build pour sessions (validates stream integrity and includes open session)
        List<PourSession> sessions = buildPourSessions(events, tap.flowVolume());

        // 4. Obtain snapshot timestamp from the time provider
        Instant snapshot = timeProvider.now();

        // 5. Return report
        return new TapUsageReport(UUID.randomUUID(), snapshot, tapId, sessions);
    }

    /**
     * Replays the event stream to produce a list of pour sessions.
     *
     * <p>The algorithm scans events in order, maintaining a single open session.
     * It validates that OPEN and CLOSE events alternate correctly. Any deviation
     * (two OPENs in a row or a CLOSE without an OPEN) triggers a
     * {@link CorruptedEventStreamException}. After processing all events, if a
     * session is still open (no closing event), it is added to the list with
     * {@code closedAt = null}.</p>
     *
     * @param events     the list of domain events in ascending chronological order
     * @param flowVolume the fixed flow rate of the tap in litres per second
     * @return a list of pour sessions (both completed and open); never {@code null}
     * @throws CorruptedEventStreamException if the event sequence violates the
     *                                       alternating OPEN/CLOSE pattern
     */
    private List<PourSession> buildPourSessions(List<TapEvent> events, double flowVolume) {
        List<PourSession> sessions = new ArrayList<>();
        Instant openTime = null;

        for (TapEvent event : events) {
            if (event.status().equals("open")) {
                if (openTime != null) {
                    String msg = String.format("Corrupted event stream for tap %s: duplicate OPEN at %s (previous OPEN at %s)",
                            event.tapId(), event.occurredAt(), openTime);
                    log.error(msg);
                    throw new CorruptedEventStreamException(msg);
                }
                openTime = event.occurredAt();
            } else if (event.status().equals("close")) {
                if (openTime == null) {
                    String msg = String.format("Corrupted event stream for tap %s: CLOSE without OPEN at %s",
                            event.tapId(), event.occurredAt());
                    log.error(msg);
                    throw new CorruptedEventStreamException(msg);
                }
                sessions.add(createSession(openTime, event.occurredAt(), flowVolume));
                openTime = null;
            }
        }

        // If a session is still open after processing all events, include it with closedAt = null
        if (openTime != null) {
            sessions.add(createSession(openTime, null, flowVolume));
        }

        return sessions;
    }

    /**
     * Creates a single pour session from opening and (optional) closing timestamps.
     *
     * <p>The session uses the tap's flow volume and the current price per litre
     * (obtained from {@link PricingPort}) to calculate the total volume dispensed
     * and the total cost. If {@code closedAt} is {@code null}, the session is still
     * open; its {@code totalVolumeDispensed()} and {@code totalSpent()} will be
     * calculated up to the snapshot time (provided later by the report).</p>
     *
     * @param openedAt   the timestamp when the session began (never {@code null})
     * @param closedAt   the timestamp when the session ended (may be {@code null} for open session)
     * @param flowVolume the tap's fixed flow rate (litres per second)
     * @return a fully computed {@link PourSession} with volume and cost
     */
    private PourSession createSession(Instant openedAt, Instant closedAt, double flowVolume) {
        double pricePerLiter = pricingPort.getPricePerLiter();
        return new PourSession("", flowVolume, openedAt, closedAt, pricePerLiter);
    }
}