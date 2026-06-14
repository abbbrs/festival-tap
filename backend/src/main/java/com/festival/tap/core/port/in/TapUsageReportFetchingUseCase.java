package com.festival.tap.core.port.in;

import com.festival.tap.core.domain.TapUsageReport;
import com.festival.tap.core.exception.TapNotFoundException;
import com.festival.tap.core.port.in.command.FetchUsageReportCommand;

/**
 * <h1>Tap Usage Report Fetching Use Case (Inbound Port)</h1>
 *
 * <p>This use case materializes a read‑only analytical report of usage and spending
 * for a specific tap by replaying its immutable event stream. It does not write
 * any data; it only reads from the event store and performs deterministic calculations.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Inbound (Driving) Port</b> – Exposes a query to outer adapters
 * (e.g., REST controller) to fetch usage statistics. The adapter creates a
 * {@link FetchUsageReportCommand} from the request path parameter and invokes
 * this method.</p>
 *
 * <h2>Behavioural Contract</h2>
 * <ol>
 *   <li><b>Validate tap existence</b> – Uses the outbound
 *       {@link com.festival.tap.core.port.out.TapRegistryPort} to ensure the
 *       tap ID (from the command) exists. If not, throws {@link TapNotFoundException}
 *       (mapped to HTTP 404).</li>
 *   <li><b>Fetch event stream</b> – Uses the outbound
 *       {@link com.festival.tap.core.port.out.TapEventFetchingPort#streamForTap(String)}
 *       to retrieve all events for the tap, in ascending chronological order
 *       (oldest first).</li>
 *   <li><b>Reduce events to usage sessions</b> – Process the event stream to
 *       build a list of {@link com.festival.tap.core.domain.PourSession} objects:
 *       <ul>
 *         <li>Iterate through events in order.</li>
 *         <li>When an {@code "open"} event is encountered, start a new session,
 *             recording the {@code openedAt} timestamp (from the event’s
 *             {@code occurredAt}).</li>
 *         <li>When a {@code "close"} event is encountered, complete the current
 *             session with the {@code closedAt} timestamp.</li>
 *         <li>If a {@code "close"} occurs without a preceding {@code "open"},
 *             the stream is considered corrupted; the implementation must throw
 *             a {@link com.festival.tap.core.exception.CorruptedEventStreamException}.</li>
 *         <li>If an {@code "open"} occurs while a session is already open,
 *             the stream is considered corrupted; the implementation must throw
 *             a {@code CorruptedEventStreamException}.</li>
 *         <li>After processing all events, if a session is still open (i.e., the
 *             last event was an {@code "open"}), the implementation includes that
 *             session in the report with {@code closedAt = null}. This allows
 *             clients to see the currently active pour.</li>
 *       </ul>
 *   </li>
 *   <li><b>Retrieve tap configuration</b> – Obtain the tap’s {@code flowVolume}
 *       (litres per second) from the registry
 *       ({@link com.festival.tap.core.port.out.TapRegistryPort#findById(String)}).
 *       If not found, the report cannot be built (throw exception).</li>
 *   <li><b>Calculate totals per session</b> – For each completed session:
 *       <ul>
 *         <li>Duration in seconds = {@code closedAt - openedAt}.</li>
 *         <li>Volume = duration × flowVolume.</li>
 *         <li>Total spent = volume × pricePerLiter (price is retrieved from
 *             {@link com.festival.tap.core.port.out.PricingPort}).</li>
 *       </ul>
 *       For an open session, the {@code totalVolumeDispensed()} and {@code totalSpent()}
 *       are calculated up to the current time (using {@link java.time.Instant#now()}) –
 *       this is handled by the {@code PourSession} domain record.</li>
 *   <li><b>Build aggregate report</b> – Return a {@link TapUsageReport} containing:
 *       <ul>
 *         <li>Total amount (sum of all completed sessions; open sessions contribute
 *             zero because they are not finalised).</li>
 *         <li>List of usage sessions (each with opened_at, closed_at (may be null),
 *             flow_volume, total_spent).</li>
 *       </ul>
 *   </li>
 * </ol>
 *
 * <h2>Integration with Other Components</h2>
 * <ul>
 *   <li><b>Outbound ports used:</b>
 *     <ul>
 *       <li>{@link com.festival.tap.core.port.out.TapEventFetchingPort} – to get the event stream.</li>
 *       <li>{@link com.festival.tap.core.port.out.TapRegistryPort} – to get flow volume and validate existence.</li>
 *       <li>{@link com.festival.tap.core.port.out.PricingPort} – to obtain current price per litre.</li>
 *     </ul>
 *   </li>
 *   <li><b>No writes</b> – This is a pure read‑side operation, suitable for CQRS.</li>
 * </ul>
 *
 * <h2>Error Handling & HTTP Status Mapping</h2>
 * <ul>
 *   <li>Invalid command (null/blank tapId) – already rejected by {@link FetchUsageReportCommand}
 *       (throws {@link com.festival.tap.core.exception.InvalidTapCommandException} → 400).</li>
 *   <li>{@link TapNotFoundException} → 404 Not Found.</li>
 *   <li>{@link com.festival.tap.core.exception.CorruptedEventStreamException} → 500 Internal Server Error
 *       (error code {@code CORRUPTED_EVENT_STREAM}).</li>
 *   <li>If the event stream is empty → return a report with zero amount and empty usages (200 OK).</li>
 *   <li>Any other exception (e.g., database connection failure) → 500.</li>
 * </ul>
 *
 * <h2>Business Risk if this Use Case Fails</h2>
 * <ul>
 *   <li><b>P0 – Incorrect revenue reporting:</b> If the reduction logic mis‑pairs
 *       OPEN/CLOSE events or ignores corruption, financial reports become
 *       unreliable, leading to wrong billing and potential revenue leakage.</li>
 *   <li><b>P0 – Missing flow volume:</b> If the tap registry does not contain
 *       the flow volume, volume and cost cannot be computed; the report may
 *       be incomplete or error out.</li>
 *   <li><b>P1 – Open session omission:</b> If open sessions are not included,
 *       clients cannot see currently active pours, degrading user experience.</li>
 *   <li><b>P1 – Performance:</b> Replaying long event streams for every request
 *       may become slow; consider adding snapshots or a materialised view
 *       in later stages.</li>
 * </ul>
 *
 * @see FetchUsageReportCommand
 * @see TapUsageReport
 * @see com.festival.tap.core.domain.TapEvent
 * @see com.festival.tap.core.port.out.TapEventFetchingPort
 * @see com.festival.tap.core.port.out.TapRegistryPort
 * @see TapNotFoundException
 * @see com.festival.tap.core.exception.CorruptedEventStreamException
 */
public interface TapUsageReportFetchingUseCase {

    /**
     * Reconstructs the tap timeline from its event stream and materializes
     * a consumption report containing aggregated usage sessions and total spending.
     *
     * <p>If the tap ID does not exist in the registry, a
     * {@link TapNotFoundException} is thrown. If the tap exists but has no
     * events, the report contains an empty usage list and zero amount.</p>
     *
     * <p>If the event stream ends with an {@code "open"} event, the report
     * includes a usage session with {@code closedAt = null} (ongoing pour).</p>
     *
     * @param command the command containing the unique identification code of the target tap
     * @return a fully calculated {@link TapUsageReport} with all usage sessions
     *         (including open sessions) and total amount; never {@code null}
     * @throws TapNotFoundException if the tap ID does not exist in the registry
     * @throws com.festival.tap.core.exception.CorruptedEventStreamException if the event stream is malformed
     */
    TapUsageReport fetchReportFor(FetchUsageReportCommand command);
}